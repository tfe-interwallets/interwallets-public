package com.interwallets.transfer.application;

import static com.interwallets.transfer.application.WalletSimulator.Failure.REJECT;
import static com.interwallets.transfer.application.WalletSimulator.Failure.TIMEOUT_AFTER;
import static com.interwallets.transfer.application.WalletSimulator.Failure.TIMEOUT_BEFORE;
import static com.interwallets.transfer.domain.LegType.COMPENSATION;
import static com.interwallets.transfer.domain.LegType.CREDIT;
import static com.interwallets.transfer.domain.LegType.DEBIT;
import static com.interwallets.transfer.domain.TransferStatus.COMPLETED;
import static com.interwallets.transfer.domain.TransferStatus.DEBITED;
import static com.interwallets.transfer.domain.TransferStatus.PENDING_VERIFICATION;
import static com.interwallets.transfer.domain.TransferStatus.REJECTED;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.interwallets.transfer.application.port.TransferProvider.Operation;
import com.interwallets.transfer.domain.LegType;
import com.interwallets.transfer.domain.ProviderResult;
import com.interwallets.transfer.domain.TransferOrder;
import com.interwallets.transfer.infrastructure.persistence.TransferLegRepository;
import com.interwallets.transfer.infrastructure.persistence.TransferOrderRepository;
import com.interwallets.transfer.infrastructure.recovery.VerificationJob;
import jakarta.servlet.Filter;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

@SpringBootTest(properties = {
        "eureka.client.enabled=false",
        "spring.cloud.function.definition=",
        "app.transfer.mock-enabled=false",
        "app.transfer.verification.enabled=true",
        "app.transfer.verification.poll-interval=1h",
        "app.transfer.verification.initial-delay=10s",
        "app.transfer.verification.max-delay=40s",
        "app.transfer.verification.lease=1m"
})
@Testcontainers(disabledWithoutDocker = true)
@Import(WalletSimulator.class)
class TransferRecoveryTests {

    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17-alpine");

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @MockitoBean
    private Clock clock;

    @MockitoBean
    private JwtDecoder decoder;

    @Autowired
    private VerificationJob job;

    @Autowired
    private TransferCheck checks;

    @Autowired
    private TransferExecutionService execution;

    @Autowired
    private TransferRegistrationService registration;

    @Autowired
    private TransferJournal journal;

    @Autowired
    private WalletSimulator wallet;

    @Autowired
    private TransferOrderRepository orders;

    @Autowired
    private TransferLegRepository legs;

    @Autowired
    private JdbcTemplate jdbc;

    private Instant now = Instant.parse("2026-12-14T12:00:00Z");

    @BeforeEach
    void reset() {
        jdbc.execute("TRUNCATE transfer_order, transfer_leg, idempotency_record, outbox_event");
        wallet.reset();
        when(clock.instant()).thenAnswer(invocation -> now);
    }

    @Test
    void checkEndpointUsesTheSamePersistentWorkflow(@Autowired WebApplicationContext context) throws Exception {
        wallet.fail(CREDIT, TIMEOUT_AFTER);
        UUID id = execution.execute(command()).getId();
        var mvc = MockMvcBuilders.webAppContextSetup(context)
                .addFilters(context.getBean("springSecurityFilterChain", Filter.class))
                .build();
        when(decoder.decode("owner")).thenReturn(token("owner", wallet.owner));
        when(decoder.decode("other")).thenReturn(token("other", "other"));

        mvc.perform(post("/api/transfers/{id}/check", id).header("Authorization", "Bearer other"))
                .andExpect(status().isNotFound());
        assertThat(wallet.lookups()).isZero();
        mvc.perform(post("/api/transfers/{id}/check", id).header("Authorization", "Bearer owner"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.transfer.status").value("completed"))
                .andExpect(jsonPath("$.snapshot.history[0].id").value(id.toString()));
        assertThat(order(id).getStatus()).isEqualTo(COMPLETED);
        assertThat(wallet.calls(CREDIT)).isOne();
    }

    private static Jwt token(String token, String subject) {
        return Jwt.withTokenValue(token).header("alg", "RS256").subject(subject)
                .claim("scope", "transfers:write").build();
    }

    @Test
    void onlyOwnerCanCheckAndAConfirmedCreditIsNeverRepeated() {
        wallet.fail(CREDIT, TIMEOUT_AFTER);
        String id = execution.execute(command()).getId().toString();

        assertThat(checks.check("other", id)).isEmpty();
        assertThat(checks.check(wallet.owner, "invalid")).isEmpty();
        assertThat(wallet.lookups()).isZero();
        assertThat(checks.check(wallet.owner, id).orElseThrow().transfer().status()).isEqualTo("completed");
        assertThat(checks.check(wallet.owner, id).orElseThrow().transfer().status()).isEqualTo("completed");
        advance(500);
        job.runDueChecks();

        assertThat(wallet.lookups()).isOne();
        assertThat(wallet.calls(CREDIT)).isOne();
        assertThat(wallet.calls(COMPENSATION)).isZero();
    }

    @Test
    void manualChecksKeepTheAutomaticDeadlineAndBackoffContinuesAtTheCap() {
        wallet.fail(CREDIT, TIMEOUT_BEFORE);
        UUID id = execution.execute(command()).getId();
        for (int delay : new int[] {10, 20, 40, 40, 40}) {
            Instant due = now.plusSeconds(delay);
            advance(delay - 1);
            int previous = wallet.lookups();
            job.runDueChecks();
            assertThat(wallet.lookups()).isEqualTo(previous);

            checks.check(wallet.owner, id.toString());
            assertThat(order(id).getNextCheckAt()).isEqualTo(due);
            advance(1);
            job.runDueChecks();
            assertThat(wallet.lookups()).isEqualTo(previous + 2);
        }
        assertThat(order(id).getStatus()).isEqualTo(PENDING_VERIFICATION);
        assertThat(wallet.calls(CREDIT)).isOne();
        assertThat(wallet.calls(COMPENSATION)).isZero();
        assertThat(eventCount("TransferPendingVerification")).isOne();

        wallet.resolve(reference(id, CREDIT), ProviderResult.rejected("provider"));
        advance(40);
        job.runDueChecks();
        assertThat(order(id).getStatus()).isEqualTo(REJECTED);
        assertThat(order(id).getNextCheckAt()).isNull();
        assertThat(wallet.calls(COMPENSATION)).isOne();
        assertThat(wallet.balance(wallet.source)).isEqualByComparingTo("480");
    }

    @ParameterizedTest
    @EnumSource(LegType.class)
    void resumesFromLostReplyAtEachStage(LegType stage) {
        if (stage == COMPENSATION) {
            wallet.fail(CREDIT, REJECT);
        }
        wallet.fail(stage, TIMEOUT_AFTER);
        UUID id = execution.execute(command()).getId();

        advance(10);
        job.runDueChecks();

        assertThat(order(id).getStatus()).isEqualTo(stage == COMPENSATION ? REJECTED : COMPLETED);
        assertThat(wallet.calls(DEBIT)).isOne();
        assertThat(wallet.calls(CREDIT)).isOne();
        assertThat(wallet.calls(COMPENSATION)).isEqualTo(stage == COMPENSATION ? 1 : 0);
        assertThat(wallet.balance(wallet.source).add(wallet.balance(wallet.destination)))
                .isEqualByComparingTo("10356.54");
    }

    @ParameterizedTest
    @EnumSource(LegType.class)
    void recoversCommittedIntentAfterCrashBeforeRecordingTheReceipt(LegType interrupted) {
        RegisterTransfer command = command();
        UUID id = registration.register(command).order().getId();
        if (interrupted == COMPENSATION) {
            wallet.fail(CREDIT, REJECT);
        }
        for (LegType stage : new LegType[] {DEBIT, CREDIT, COMPENSATION}) {
            var claim = journal.reserve(id, false).orElseThrow();
            assertThat(claim.type()).isEqualTo(stage);
            assertThat(journal.begin(claim)).isTrue();
            var account = wallet.authorizedAccount(wallet.owner, stage == CREDIT ? wallet.destination : wallet.source);
            var result = wallet.execute(new Operation(claim.reference(), stage, account.orElseThrow(),
                    command.amount(), command.correlationId(), id, null));
            if (stage == interrupted) {
                break;
            }
            journal.record(claim, result, false);
        }

        advance(61);
        job.runDueChecks();

        assertThat(order(id).getStatus()).isEqualTo(interrupted == COMPENSATION ? REJECTED : COMPLETED);
        assertThat(wallet.calls(interrupted)).isOne();
        assertThat(wallet.lookups()).isOne();
    }

    @Test
    void concurrentManualCheckDoesNotCompeteWithTheJobOrDuplicateARefund() throws Exception {
        wallet.fail(CREDIT, TIMEOUT_BEFORE);
        UUID id = execution.execute(command()).getId();
        wallet.resolve(reference(id, CREDIT), ProviderResult.rejected("provider"));
        advance(10);
        CountDownLatch entered = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        wallet.onLookup(() -> {
            entered.countDown();
            await(release);
        });

        try (var pool = Executors.newSingleThreadExecutor()) {
            var automatic = pool.submit(job::runDueChecks);
            try {
                await(entered);
                var result = checks.check(wallet.owner, id.toString()).orElseThrow();
                assertThat(result.transfer().status()).isEqualTo("pending");
            } finally {
                release.countDown();
            }
            automatic.get(10, TimeUnit.SECONDS);
        }
        assertThat(wallet.lookups()).isOne();
        assertThat(wallet.calls(COMPENSATION)).isOne();
        assertThat(eventCount("TransferCompensated")).isOne();
    }

    @Test
    void losingTheDestinationAfterDebitDoesNotAuthorizeCreditOrCompensation() {
        wallet.fail(DEBIT, TIMEOUT_AFTER);
        UUID id = execution.execute(command()).getId();
        wallet.unlink(wallet.destination);

        advance(10);
        job.runDueChecks();
        advance(61);
        job.runDueChecks();

        assertThat(order(id).getStatus()).isEqualTo(DEBITED);
        assertThat(wallet.calls(DEBIT)).isOne();
        assertThat(wallet.calls(CREDIT)).isZero();
        assertThat(wallet.calls(COMPENSATION)).isZero();
        assertThat(eventCount("TransferDebited")).isOne();
    }

    @Test
    void expiredWorkerCannotOverwriteACompletedOrder() {
        wallet.fail(CREDIT, TIMEOUT_AFTER);
        UUID id = execution.execute(command()).getId();
        advance(10);
        var stale = journal.reserve(id, false).orElseThrow();
        advance(61);
        job.runDueChecks();

        assertThat(journal.record(stale, ProviderResult.rejected("provider"), false)).isEmpty();
        assertThat(order(id).getStatus()).isEqualTo(COMPLETED);
        assertThat(wallet.calls(COMPENSATION)).isZero();
        assertThat(eventCount("TransferCompleted")).isOne();
    }

    private void advance(int seconds) {
        now = now.plusSeconds(seconds);
    }

    private RegisterTransfer command() {
        return new RegisterTransfer(wallet.owner, UUID.randomUUID(), wallet.source, wallet.destination,
                10000, "USD", UUID.randomUUID());
    }

    private TransferOrder order(UUID id) {
        return orders.findById(id).orElseThrow();
    }

    private UUID reference(UUID id, LegType type) {
        return legs.findByOrderId(id).stream().filter(leg -> leg.getType() == type)
                .findFirst().orElseThrow().getId();
    }

    private int eventCount(String type) {
        return jdbc.queryForObject("SELECT count(*) FROM outbox_event WHERE type = ?", Integer.class, type);
    }

    private static void await(CountDownLatch latch) {
        try {
            assertThat(latch.await(10, TimeUnit.SECONDS)).isTrue();
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new AssertionError(ex);
        }
    }
}
