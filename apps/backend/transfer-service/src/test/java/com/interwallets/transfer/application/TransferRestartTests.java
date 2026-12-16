package com.interwallets.transfer.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.interwallets.transfer.TransferServiceApplication;
import com.interwallets.transfer.domain.LegType;
import com.interwallets.transfer.domain.TransferStatus;
import com.interwallets.transfer.infrastructure.outbox.OutboxPublisher;
import com.interwallets.transfer.infrastructure.persistence.TransferOrderRepository;
import com.interwallets.transfer.infrastructure.recovery.VerificationJob;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.kafka.KafkaContainer;
import org.testcontainers.postgresql.PostgreSQLContainer;

@Testcontainers(disabledWithoutDocker = true)
class TransferRestartTests {

    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17-alpine");

    @Container
    static final KafkaContainer KAFKA = new KafkaContainer("apache/kafka:4.0.0");

    // The external ledger and database outlive both application contexts.
    private final WalletSimulator wallet = new WalletSimulator();

    @Test
    void restartsWithTheOriginalReferenceAndPersistedDeadline() {
        wallet.reset();
        wallet.fail(LegType.CREDIT, WalletSimulator.Failure.TIMEOUT_AFTER);
        wallet.delayEvidenceFor(2);
        Instant start = Instant.parse("2026-12-14T12:00:00Z");
        UUID correlationId = UUID.randomUUID();
        UUID id;
        try (var first = startAt(start)) {
            RegisterTransfer command = new RegisterTransfer(wallet.owner, UUID.randomUUID(),
                    wallet.source, wallet.destination, 10000, "USD", correlationId);
            id = first.getBean(TransferExecutionService.class).execute(command).getId();
            var checks = first.getBean(TransferCheck.class);
            for (int attempt = 0; attempt < 2; attempt++) {
                var result = checks.check(wallet.owner, id.toString()).orElseThrow();
                assertThat(result.transfer().status()).isEqualTo("pending");
            }
            assertThat(wallet.lookups()).isEqualTo(2);
        }

        try (var restarted = startAt(start.plusSeconds(10))) {
            var orders = restarted.getBean(TransferOrderRepository.class);
            var pending = orders.findById(id).orElseThrow();
            assertThat(pending.getStatus()).isEqualTo(TransferStatus.PENDING_VERIFICATION);
            assertThat(pending.getNextCheckAt()).isEqualTo(start.plusSeconds(10));
            assertThat(pending.getCheckAttempts()).isOne();

            restarted.getBean(VerificationJob.class).runDueChecks();

            assertThat(orders.findById(id).orElseThrow().getStatus()).isEqualTo(TransferStatus.COMPLETED);
            assertThat(wallet.lookups()).isEqualTo(3);
            var publisher = restarted.getBean(OutboxPublisher.class);
            for (int i = 0; i < 4; i++) {
                publisher.publishPendingEvents();
            }
            TransferEventProbe.assertRecoveredCredit(KAFKA.getBootstrapServers(), id, correlationId);
            assertThat(wallet.calls(LegType.DEBIT)).isOne();
            assertThat(wallet.calls(LegType.CREDIT)).isOne();
            assertThat(wallet.calls(LegType.COMPENSATION)).isZero();
            assertThat(wallet.balance(wallet.source)).isEqualByComparingTo("380.00");
            assertThat(wallet.balance(wallet.destination)).isEqualByComparingTo("9976.54");
        }
    }

    private ConfigurableApplicationContext startAt(Instant now) {
        return new SpringApplicationBuilder(TransferServiceApplication.class, FixedTime.class)
                .initializers(context -> context.getBeanFactory().registerSingleton("testWallet", wallet))
                .run("--server.port=0", "--server.address=127.0.0.1",
                        "--eureka.client.enabled=false", "--spring.cloud.function.definition=",
                        "--spring.datasource.url=" + POSTGRES.getJdbcUrl(),
                        "--spring.datasource.username=" + POSTGRES.getUsername(),
                        "--spring.datasource.password=" + POSTGRES.getPassword(),
                        "--spring.cloud.stream.kafka.binder.brokers=" + KAFKA.getBootstrapServers(),
                        "--app.outbox.enabled=true",
                        "--app.outbox.poll-interval-ms=3600000",
                        "--app.transfer.mock-enabled=false",
                        "--app.transfer.verification.enabled=true",
                        "--app.transfer.verification.poll-interval=1h",
                        "--app.transfer.verification.initial-delay=10s",
                        "--test.instant=" + now);
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class FixedTime {

        @Bean
        @Primary
        Clock restartClock(@Value("${test.instant}") String instant) {
            return Clock.fixed(Instant.parse(instant), ZoneOffset.UTC);
        }
    }
}
