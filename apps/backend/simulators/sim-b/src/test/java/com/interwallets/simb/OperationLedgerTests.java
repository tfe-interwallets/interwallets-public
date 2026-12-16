package com.interwallets.simb;

import static org.assertj.core.api.Assertions.assertThat;

import com.interwallets.simb.api.SimBWalletController;
import com.interwallets.simb.api.SimBOperationRequest;
import com.interwallets.simb.application.OperationLedger;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.web.server.ResponseStatusException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = "management.server.port=0")
@Testcontainers(disabledWithoutDocker = true)
class OperationLedgerTests {

    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17-alpine");

    @DynamicPropertySource
    static void datasourceProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private DataSource dataSource;

    @Autowired
    private OperationLedger ledger;

    private static final String ACCOUNT = "B10001";
    private static final String HOLDER = "customer-2";

    @BeforeEach
    void reset() {
        new ResourceDatabasePopulator(new ClassPathResource("db/sim-reset.sql")).execute(dataSource);
    }

    @Test
    void resetRestoresAccountsAndRemovesReceipts(@Autowired SimBWalletController api) {
        UUID reference = UUID.randomUUID();
        var request = new SimBOperationRequest(100, "USD", reference.toString(), null);
        var receipt = api.debit(ACCOUNT, request, HOLDER);
        assertThat(receipt).containsEntry("state", "OK");
        assertThat(api.lookup(ACCOUNT, reference, HOLDER)).isEqualTo(receipt);

        var refund = new SimBOperationRequest(100, "USD", UUID.randomUUID().toString(), reference);
        assertThat(api.refund(ACCOUNT, refund, HOLDER)).containsEntry("state", "OK");
        assertThat(api.credit(ACCOUNT, new SimBOperationRequest(
                100, "USD", UUID.randomUUID().toString(), null), "other")).containsEntry("state", "REJECTED");

        reset();
        assertThat(api.lookup(ACCOUNT, reference, HOLDER)).containsEntry("state", "UNKNOWN");
        assertThat(api.credit(ACCOUNT, request, HOLDER)).containsEntry("state", "OK");
    }

    @Test
    void deduplicatesLostReplies() {
        UUID debit = UUID.randomUUID();
        var first = ledger.apply(debit, "DEBIT", ACCOUNT, 10000, "USD", null, HOLDER);
        assertThat(first.status()).isEqualTo("CONFIRMED");
        assertThat(ledger.lookup(ACCOUNT, debit, HOLDER)).isEqualTo(first);
        assertThat(ledger.apply(debit, "DEBIT", ACCOUNT, 10000, "USD", null, HOLDER)).isEqualTo(first);
        assertThatThrownBy(() -> ledger.apply(debit, "DEBIT", ACCOUNT, 1, "USD", null, HOLDER))
                .isInstanceOf(ResponseStatusException.class);
        UUID refund = UUID.randomUUID();
        var result = ledger.apply(refund, "REFUND", ACCOUNT, 10000, "USD", debit, HOLDER);
        assertThat(result.status()).isEqualTo("CONFIRMED");
        assertThat(ledger.apply(refund, "REFUND", ACCOUNT, 10000, "USD", debit, HOLDER)).isEqualTo(result);
        assertThat(ledger.apply(UUID.randomUUID(), "REFUND", ACCOUNT, 10000, "USD", debit, HOLDER).status())
                .isEqualTo("FAILED");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM wallet_txn WHERE memo IN (?, ?)",
                Integer.class, debit.toString(), refund.toString())).isEqualTo(2);
    }

    @Test
    void refusesWrongCurrencyOrHolder() {
        assertThat(ledger.apply(UUID.randomUUID(), "CREDIT", ACCOUNT, 100, "ARS", null, HOLDER).status())
                .isEqualTo("FAILED");
        assertThat(ledger.apply(UUID.randomUUID(), "CREDIT", ACCOUNT, 100, "USD", null, "other").status())
                .isEqualTo("FAILED");
        assertThat(ledger.lookup(ACCOUNT, UUID.randomUUID(), HOLDER).status()).isEqualTo("UNKNOWN");
    }

    @Test
    void serializesDebitsBeyondAvailableFunds() {
        jdbc.update("UPDATE wallet_balance SET ledger_minor = 48000 WHERE acct = ?", ACCOUNT);
        var first = CompletableFuture.supplyAsync(this::debit);
        var second = CompletableFuture.supplyAsync(this::debit);
        assertThat(java.util.List.of(first.join(), second.join())).containsExactlyInAnyOrder("CONFIRMED", "FAILED");
    }

    @Test
    void movementFailureRollsBackBalanceAndReceipt() {
        UUID reference = UUID.randomUUID();
        String balance = "SELECT ledger_minor FROM wallet_balance WHERE acct = ?";
        Long before = jdbc.queryForObject(balance, Long.class, ACCOUNT);
        jdbc.update("UPDATE wallet_txn SET txn = ? WHERE txn = 'B-TXN-0001'", "B-" + reference);
        assertThatThrownBy(() -> ledger.apply(reference, "DEBIT", ACCOUNT, 100, "USD", null, HOLDER))
                .isInstanceOf(org.springframework.dao.DuplicateKeyException.class);
        assertThat(jdbc.queryForObject(balance, Long.class, ACCOUNT)).isEqualTo(before);
        assertThat(ledger.lookup(ACCOUNT, reference, HOLDER).status()).isEqualTo("UNKNOWN");
    }

    private String debit() {
        return ledger.apply(UUID.randomUUID(), "DEBIT", ACCOUNT, 30000, "USD", null, HOLDER).status();
    }
}
