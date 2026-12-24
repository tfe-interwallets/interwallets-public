package com.interwallets.transfer.application;

import static com.interwallets.transfer.application.WalletSimulator.Failure.REJECT;
import static com.interwallets.transfer.domain.LegType.COMPENSATION;
import static com.interwallets.transfer.domain.LegType.CREDIT;
import static com.interwallets.transfer.domain.LegType.DEBIT;
import static com.interwallets.transfer.domain.TransferStatus.COMPLETED;
import static com.interwallets.transfer.domain.TransferStatus.PENDING_VERIFICATION;
import static com.interwallets.transfer.domain.TransferStatus.REJECTED;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.interwallets.transfer.domain.LegStatus;
import com.interwallets.transfer.domain.LegType;
import com.interwallets.transfer.domain.TransferLeg;
import com.interwallets.transfer.domain.TransferOrder;
import com.interwallets.transfer.infrastructure.persistence.TransferLegRepository;
import com.interwallets.transfer.infrastructure.persistence.TransferOrderRepository;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

@SpringBootTest(properties = {
        "eureka.client.enabled=false",
        "spring.cloud.function.definition=",
        "app.transfer.mock-enabled=false"
})
@Testcontainers(disabledWithoutDocker = true)
@Import({TransferExecutionService.class, WalletSimulator.class})
class TransferExecutionTests {

    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17-alpine");

    @DynamicPropertySource
    static void datasourceProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Autowired
    private TransferOrderRepository orders;

    @Autowired
    private TransferLegRepository legs;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private WalletSimulator wallet;

    @Autowired
    private TransferExecutionService service;

    @BeforeEach
    void setUp() {
        wallet.reset();
    }

    @Test
    void replaysOnlyTheOriginalRequestAfterTheDestinationIsUnlinked() {
        RegisterTransfer original = request(10000);
        TransferOrder settled = service.execute(original);
        wallet.unlink(original.destinationAccountId());

        assertThat(service.execute(original).getId()).isEqualTo(settled.getId());
        var changed = new RegisterTransfer(original.userSub(), original.idempotencyKey(),
                original.sourceAccountId(), original.destinationAccountId(), 20000,
                original.currency(), UUID.randomUUID());
        assertThatThrownBy(() -> service.execute(changed)).isInstanceOf(IdempotencyConflictException.class);
        assertThatThrownBy(() -> service.execute(request(10000)))
                .isInstanceOf(TransferOperations.UnknownAccountException.class);
        assertThat(wallet.calls(DEBIT)).isOne();
        assertThat(wallet.calls(CREDIT)).isOne();
        assertEvents(settled, "TransferCreated", "TransferDebited", "TransferCompleted");
    }

    @Test
    void settlesOnceAndReplaysThePersistedOrder() {
        RegisterTransfer request = request(10000);
        TransferOrder order = service.execute(request);

        assertThat(order.getStatus()).isEqualTo(COMPLETED);
        assertThat(service.execute(request).getId()).isEqualTo(order.getId());
        assertThat(wallet.calls(DEBIT)).isOne();
        assertThat(wallet.calls(CREDIT)).isOne();
        assertBalances("380.00", "9976.54");
        assertEvents(order, "TransferCreated", "TransferDebited", "TransferCompleted");
        assertThat(legs.findByOrderId(order.getId())).hasSize(2).allSatisfy(leg -> {
            assertThat(leg.getStatus()).isEqualTo(LegStatus.CONFIRMED);
            assertThat(leg.getAttempts()).isOne();
            assertThat(leg.getProviderRef()).isEqualTo("receipt-" + leg.getId());
        });
    }

    @Test
    void rejectsAnAliasForTheSameExternalAccount() {
        UUID alias = wallet.aliasOf(wallet.source);
        assertThatThrownBy(() -> service.execute(request(wallet.owner, alias, 100)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(wallet.calls(DEBIT)).isZero();
    }

    @ParameterizedTest
    @CsvSource({
            "SUCCESS,            380.00, 9976.54",
            "INSUFFICIENT_FUNDS, 480.00, 9876.54",
            "COMPENSATION,       480.00, 9876.54",
            "CREDIT_RECOVERY,    380.00, 9976.54"
    })
    void verifiesRepeatedLocalTransfers(TransferPilot.Scenario scenario, String source, String destination) {
        TransferPilot.measure(scenario, wallet, service);

        // The pilot checks each run; this pins where the money ended up after the last one.
        assertThat(wallet.balance(wallet.source)).isEqualByComparingTo(source);
        assertThat(wallet.balance(wallet.destination)).isEqualByComparingTo(destination);
    }

    @Test
    void changingTheAmountOnAReplayCannotStartAnotherDebit() {
        RegisterTransfer original = request(10000);
        service.execute(original);
        RegisterTransfer changed = new RegisterTransfer(original.userSub(), original.idempotencyKey(),
                original.sourceAccountId(), original.destinationAccountId(), 20000,
                original.currency(), UUID.randomUUID());

        assertThatThrownBy(() -> service.execute(changed)).isInstanceOf(IdempotencyConflictException.class);
        assertThat(wallet.calls(DEBIT)).isOne();
        assertThat(wallet.calls(CREDIT)).isOne();
        assertBalances("380.00", "9976.54");
    }

    @Test
    void deniesForeignMissingAndDifferentCurrencyAccountsBeforeRegistration() {
        UUID eur = wallet.link("B", "EUR", "100.00");
        assertThatThrownBy(() -> service.execute(request("other", wallet.destination, 100)))
                .isInstanceOf(TransferOperations.UnknownAccountException.class);
        assertThatThrownBy(() -> service.execute(request(wallet.owner, UUID.randomUUID(), 100)))
                .isInstanceOf(TransferOperations.UnknownAccountException.class);
        assertThatThrownBy(() -> service.execute(request(wallet.owner, eur, 100)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(orders.findByUserSubOrderByCreatedAtDescIdDesc(wallet.owner)).isEmpty();
        assertThat(wallet.calls(DEBIT)).isZero();
    }

    @Test
    void rejectedDebitDoesNotReachDestination() {
        TransferOrder order = service.execute(request(48001));

        assertThat(order.getStatus()).isEqualTo(REJECTED);
        assertThat(order.getRejection()).isEqualTo("balance");
        assertThat(wallet.calls(CREDIT)).isZero();
        assertThat(wallet.calls(COMPENSATION)).isZero();
        assertBalances("480.00", "9876.54");
        assertEvents(order, "TransferCreated", "TransferRejected");
    }

    @Test
    void definitiveCreditFailureReturnsFundsOnceBeforeRejecting() {
        wallet.fail(CREDIT, REJECT);
        RegisterTransfer request = request(10000);
        TransferOrder order = service.execute(request);

        assertThat(service.execute(request).getStatus()).isEqualTo(REJECTED);
        assertThat(order.getRejection()).isEqualTo("provider");
        assertThat(wallet.calls(COMPENSATION)).isOne();
        assertBalances("480.00", "9876.54");
        assertEvents(order, "TransferCreated", "TransferDebited", "TransferCompensationStarted",
                "TransferCompensated", "TransferRejected");
    }

    @ParameterizedTest
    @CsvSource({
            "DEBIT,        TIMEOUT_BEFORE, 480.00, 9876.54",
            "DEBIT,        TIMEOUT_AFTER,  380.00, 9876.54",
            "CREDIT,       TIMEOUT_BEFORE, 380.00, 9876.54",
            "CREDIT,       TIMEOUT_AFTER,  380.00, 9976.54",
            "COMPENSATION, TIMEOUT_BEFORE, 380.00, 9876.54",
            "COMPENSATION, TIMEOUT_AFTER,  480.00, 9876.54",
            "COMPENSATION, REJECT,         380.00, 9876.54"
    })
    void unresolvedOperationStopsTheSaga(
            LegType type, WalletSimulator.Failure failure, String source, String destination) {
        if (type == COMPENSATION) {
            wallet.fail(CREDIT, REJECT);
        }
        wallet.fail(type, failure);
        RegisterTransfer request = request(10000);
        TransferOrder order = service.execute(request);

        assertThat(order.getStatus()).isEqualTo(PENDING_VERIFICATION);
        assertThat(service.execute(request).getStatus()).isEqualTo(PENDING_VERIFICATION);
        assertThat(order.getRejection()).isNull();
        assertThat(wallet.calls(DEBIT)).isOne();
        assertThat(wallet.calls(CREDIT)).isEqualTo(type == DEBIT ? 0 : 1);
        assertThat(wallet.calls(COMPENSATION)).isEqualTo(type == COMPENSATION ? 1 : 0);
        assertBalances(source, destination);
        assertThat(legs.findByOrderId(order.getId())).filteredOn(leg -> leg.getType() == type)
                .extracting(TransferLeg::getStatus)
                .containsExactly(failure == REJECT ? LegStatus.FAILED : LegStatus.UNKNOWN);
        assertThat(jdbc.queryForObject("""
                SELECT count(*) FROM outbox_event
                WHERE aggregate_id = ? AND type = 'TransferPendingVerification'
                """, Integer.class, order.getId())).isOne();
    }

    @Test
    void concurrentOrdersCannotOverdrawTheSource() throws Exception {
        List<TransferOrder> orders = executeTogether(request(30000), request(30000));

        assertThat(orders).extracting(TransferOrder::getStatus).containsExactlyInAnyOrder(COMPLETED, REJECTED);
        assertBalances("180.00", "10176.54");
        assertThat(wallet.calls(CREDIT)).isOne();
    }

    @Test
    void simultaneousSubmissionsOfTheSameKeyDispatchOnlyOnce() throws Exception {
        RegisterTransfer command = request(10000);
        List<TransferOrder> results = executeTogether(command, command);

        assertThat(results.getFirst().getId()).isEqualTo(results.getLast().getId());
        assertThat(wallet.calls(DEBIT)).isOne();
        assertThat(wallet.calls(CREDIT)).isOne();
        assertBalances("380.00", "9976.54");
        assertEvents(results.getFirst(), "TransferCreated", "TransferDebited", "TransferCompleted");
    }

    private List<TransferOrder> executeTogether(RegisterTransfer left, RegisterTransfer right) throws Exception {
        CyclicBarrier start = new CyclicBarrier(2);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var first = pool.submit(() -> {
                start.await(10, TimeUnit.SECONDS);
                return service.execute(left);
            });
            var second = pool.submit(() -> {
                start.await(10, TimeUnit.SECONDS);
                return service.execute(right);
            });
            return List.of(first.get(30, TimeUnit.SECONDS), second.get(30, TimeUnit.SECONDS));
        }
    }

    private RegisterTransfer request(long cents) {
        return request(wallet.owner, wallet.destination, cents);
    }

    private RegisterTransfer request(String subject, UUID destination, long cents) {
        return new RegisterTransfer(subject, UUID.randomUUID(), wallet.source, destination, cents,
                "USD", UUID.randomUUID());
    }

    private void assertBalances(String source, String destination) {
        assertThat(wallet.balance(wallet.source)).isEqualByComparingTo(source);
        assertThat(wallet.balance(wallet.destination)).isEqualByComparingTo(destination);
    }

    private void assertEvents(TransferOrder order, String... events) {
        assertThat(jdbc.queryForList("""
                SELECT type FROM outbox_event WHERE aggregate_id = ? ORDER BY event_sequence
                """, String.class, order.getId())).containsExactly(events);
    }
}
