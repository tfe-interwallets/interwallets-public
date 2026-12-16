package com.interwallets.transfer.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import com.interwallets.transfer.domain.LegType;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

@SpringBootTest(properties = {
        "eureka.client.enabled=false",
        "spring.cloud.function.definition=",
        "app.transfer.mock-enabled=false",
        "app.transfer.verification.enabled=true",
        "app.transfer.verification.poll-interval=1h"
})
@Testcontainers(disabledWithoutDocker = true)
@Import(WalletSimulator.class)
class TransferIntentTests {
    @Container
    static final PostgreSQLContainer DB = new PostgreSQLContainer("postgres:17-alpine");

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", DB::getJdbcUrl);
        registry.add("spring.datasource.username", DB::getUsername);
        registry.add("spring.datasource.password", DB::getPassword);
    }

    @MockitoBean Clock clock;
    @MockitoBean JwtDecoder decoder;
    @Autowired WalletSimulator wallet;
    @Autowired TransferIntentService intents;
    @Autowired JdbcTemplate jdbc;

    Instant now = Instant.parse("2026-12-14T12:00:00Z");
    UUID key = UUID.randomUUID();

    @BeforeEach
    void setup() {
        wallet.reset();
        when(clock.instant()).thenAnswer(invocation -> now);
    }

    RegisterTransfer draft(long cents, UUID destination) {
        return new RegisterTransfer(wallet.owner, key, wallet.source, destination, cents, "USD", UUID.randomUUID());
    }

    @Test
    void replaysAfterIntentExpiry() throws Exception {
        var command = draft(100, wallet.destination);
        var intent = intents.review(command);
        assertThat(wallet.calls(LegType.DEBIT)).isZero();
        try (var pool = Executors.newFixedThreadPool(2)) {
            var a = pool.submit(() -> intents.confirm(intent.id(), command));
            var b = pool.submit(() -> intents.confirm(intent.id(), command));
            var id = a.get().getId();
            assertThat(b.get().getId()).isEqualTo(id);
            now = now.plusSeconds(300);
            assertThat(intents.confirm(intent.id(), command).getId()).isEqualTo(id);
            assertThat(wallet.calls(LegType.DEBIT)).isOne();
            assertThatThrownBy(() -> intents.confirm(intent.id(), draft(101, wallet.destination)))
                    .isInstanceOf(IdempotencyConflictException.class);
        }
    }

    @Test
    void rejectsInvalidDraftsAndExpiredIntent() {
        for (var draft : java.util.List.of(draft(1, wallet.aliasOf(wallet.source)),
                draft(1, wallet.link("B", "ARS", "1")), draft(48001, wallet.destination))) {
            assertThatThrownBy(() -> intents.review(draft)).isInstanceOf(IllegalArgumentException.class);
        }
        var command = draft(100, wallet.destination);
        var intent = intents.review(command);
        now = now.plusSeconds(300);
        assertThatThrownBy(() -> intents.confirm(intent.id(), command)).isInstanceOf(IdempotencyConflictException.class);
        assertThat(wallet.calls(LegType.DEBIT)).isZero();
    }
}
