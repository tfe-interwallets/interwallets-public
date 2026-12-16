package com.interwallets.transfer.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.interwallets.transfer.domain.LegType;
import com.interwallets.transfer.domain.ProviderResult;
import com.interwallets.transfer.infrastructure.client.IntegrationProvider;
import com.interwallets.transfer.infrastructure.client.OperationGrantIssuer;
import com.interwallets.transfer.infrastructure.client.ServiceIdentity;
import com.interwallets.transfer.infrastructure.persistence.TransferOrderRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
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
class TransferPermissionRecoveryTests {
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
    @Autowired TransferExecutionService execution;
    @Autowired TransferRegistrationService registration;
    @Autowired TransferJournal journal;
    @Autowired TransferOrderRepository orders;

    private final ServiceIdentity identity = mock(ServiceIdentity.class);
    private final RestClient.Builder client = RestClient.builder().baseUrl("http://integration");
    private final MockRestServiceServer server = MockRestServiceServer.bindTo(client).build();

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

    private TransferExecutionService dispatcher() {
        var provider = new IntegrationProvider(client.build(), identity, mock(OperationGrantIssuer.class));
        return new TransferExecutionService(wallet, provider, registration, journal, orders);
    }

    @ParameterizedTest
    @CsvSource({"CREDIT, COMPLETED", "COMPENSATION, REJECTED"})
    void tokenOutageLeavesTheWriteAvailableForRecovery(LegType stage, String expectedStatus) {
        var order = registration.register(draft(100, wallet.destination)).order();
        var debit = journal.reserve(order.getId(), false).orElseThrow();
        assertThat(journal.begin(debit)).isTrue();
        journal.record(debit, ProviderResult.confirmed("debit"), false);
        if (stage == LegType.COMPENSATION) {
            var credit = journal.reserve(order.getId(), false).orElseThrow();
            assertThat(journal.begin(credit)).isTrue();
            journal.record(credit, ProviderResult.rejected("provider"), false);
        }
        when(identity.token()).thenThrow(new ResourceAccessException("issuer offline")).thenReturn("token");
        server.expect(method(HttpMethod.POST)).andRespond(withSuccess(
                "{\"status\":\"CONFIRMED\",\"receipt\":\"confirmed-write\"}", MediaType.APPLICATION_JSON));

        var service = dispatcher();
        service.recover(order.getId());
        assertThat(attempts(order.getId(), stage.name())).isZero();
        now = now.plusSeconds(600);
        service.recover(order.getId());
        assertThat(orders.findById(order.getId()).orElseThrow().getStatus().name()).isEqualTo(expectedStatus);
        assertThat(attempts(order.getId(), stage.name())).isOne();
        server.verify();
    }

    @Test
    void expiredFactorAtIntegrationRequiresReconfirmationOfTheSameDebit() {
        var command = draft(100, wallet.destination);
        server.expect(method(HttpMethod.POST)).andRespond(withSuccess(
                "{\"status\":\"NOT_DISPATCHED\",\"rejection\":\"recent_otp_required\"}", MediaType.APPLICATION_JSON));
        var jwt = Jwt.withTokenValue("token").header("alg", "RS256").subject(wallet.owner).build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt));
        try {
            var order = dispatcher().execute(command);
            assertThat(order.getNextAction()).isEqualTo("RECONFIRM");
            assertThat(attempts(order.getId(), "DEBIT")).isZero();
            var intent = intents.reviewResume(order.getId(), wallet.owner, UUID.randomUUID());
            var resumed = intents.resume(order.getId(), intent.id(), wallet.owner);
            assertThat(resumed.getId()).isEqualTo(order.getId());
            assertThat(resumed.getStatus().name()).isEqualTo("COMPLETED");
            assertThat(wallet.calls(LegType.DEBIT)).isOne();
            server.verify();
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    private int attempts(UUID order, String type) {
        return jdbc.queryForObject("SELECT attempts FROM transfer_leg WHERE order_id = ? AND type = ?",
                Integer.class, order, type);
    }

    @Test
    void resumesOnlyUnsentCredit() {
        wallet.fail(LegType.DEBIT, WalletSimulator.Failure.TIMEOUT_AFTER);
        var command = draft(100, wallet.destination);
        var order = intents.confirm(intents.review(command).id(), command);
        wallet.revoked = wallet.destination;
        var waiting = execution.check(wallet.owner, order.getId()).orElseThrow();
        assertThat(waiting.getNextAction()).isEqualTo("RENEW");
        wallet.revoked = null;
        assertThat(execution.check(wallet.owner, order.getId()).orElseThrow().getNextAction())
                .isEqualTo("RECONFIRM");
        assertThat(wallet.calls(LegType.CREDIT)).isZero();
        key = UUID.randomUUID();
        var intent = intents.review(draft(100, wallet.destination), order.getId());
        var result = intents.resume(order.getId(), intent.id(), wallet.owner);
        assertThat(result.getId()).isEqualTo(order.getId());
        assertThat(wallet.calls(LegType.DEBIT)).isOne();
        assertThat(wallet.calls(LegType.CREDIT)).isOne();
        assertThat(wallet.calls(LegType.COMPENSATION)).isZero();
    }

    @Test
    void renewingAnUncertainDebitDoesNotAuthorizeItsCredit() {
        wallet.fail(LegType.DEBIT, WalletSimulator.Failure.TIMEOUT_AFTER);
        var command = draft(100, wallet.destination);
        var order = intents.confirm(intents.review(command).id(), command);
        wallet.revoked = wallet.source;
        assertThat(execution.check(wallet.owner, order.getId()).orElseThrow().getNextAction()).isEqualTo("RENEW");
        wallet.revoked = null;
        wallet.delayEvidenceFor(1);
        execution.check(wallet.owner, order.getId());
        var known = execution.check(wallet.owner, order.getId()).orElseThrow();
        assertThat(known.getNextAction()).isEqualTo("RECONFIRM");
        assertThat(wallet.calls(LegType.CREDIT)).isZero();
        assertThat(wallet.calls(LegType.DEBIT)).isOne();
    }

    @Test
    void queriesOnlyAffectedProvider() {
        wallet.fail(LegType.CREDIT, WalletSimulator.Failure.TIMEOUT_AFTER);
        var command = draft(100, wallet.destination);
        var order = intents.confirm(intents.review(command).id(), command);
        wallet.revoked = wallet.source;
        var result = execution.check(wallet.owner, order.getId()).orElseThrow();
        assertThat(result.getStatus().name()).isEqualTo("COMPLETED");
        assertThat(wallet.calls(LegType.CREDIT)).isOne();
    }
}
