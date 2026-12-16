package com.interwallets.sima;

import static org.assertj.core.api.Assertions.assertThat;

import com.interwallets.sima.api.SimAAccountController;
import com.interwallets.sima.api.SimAOperationRequest;
import com.interwallets.sima.application.OperationLedger;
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

    private static final String ACCOUNT = "A-0002";
    private static final String HOLDER = "customer-1";

    @BeforeEach
    void reset() {
        new ResourceDatabasePopulator(new ClassPathResource("db/sim-reset.sql")).execute(dataSource);
    }

    @Test
    void resetRestoresAccountsAndRemovesReceipts(@Autowired SimAAccountController api) {
        UUID reference = UUID.randomUUID();
        var request = new SimAOperationRequest(java.math.BigDecimal.ONE, "USD", reference.toString(), null);
        var receipt = api.debit(ACCOUNT, request, HOLDER);
        assertThat(receipt).containsEntry("status", "ACCEPTED");
        assertThat(api.lookup(ACCOUNT, reference, HOLDER)).isEqualTo(receipt);

        var refund = new SimAOperationRequest(java.math.BigDecimal.ONE, "USD", UUID.randomUUID().toString(), reference);
        assertThat(api.refund(ACCOUNT, refund, HOLDER)).containsEntry("status", "ACCEPTED");
        assertThat(api.credit(ACCOUNT, new SimAOperationRequest(
                java.math.BigDecimal.ONE, "USD", UUID.randomUUID().toString(), null), "other")).containsEntry("status", "REJECTED");

        reset();
        assertThat(api.lookup(ACCOUNT, reference, HOLDER)).containsEntry("status", "UNKNOWN");
        assertThat(api.credit(ACCOUNT, request, HOLDER)).containsEntry("status", "ACCEPTED");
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
        assertThat(jdbc.queryForObject("SELECT count(*) FROM sim_a_movement WHERE description IN (?, ?)",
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
        jdbc.update("UPDATE sim_a_balance SET available_amount = 480 WHERE account_id = ?", ACCOUNT);
        var first = CompletableFuture.supplyAsync(this::debit);
        var second = CompletableFuture.supplyAsync(this::debit);
        assertThat(java.util.List.of(first.join(), second.join())).containsExactlyInAnyOrder("CONFIRMED", "FAILED");
    }

    @Test
    void movementFailureRollsBackBalanceAndReceipt() {
        UUID reference = UUID.randomUUID();
        String balance = "SELECT available_amount * 100 FROM sim_a_balance WHERE account_id = ?";
        Long before = jdbc.queryForObject(balance, Long.class, ACCOUNT);
        jdbc.update("UPDATE sim_a_movement SET id = ? WHERE id = 'A-MOV-0004'", "A-" + reference);
        assertThatThrownBy(() -> ledger.apply(reference, "DEBIT", ACCOUNT, 100, "USD", null, HOLDER))
                .isInstanceOf(org.springframework.dao.DuplicateKeyException.class);
        assertThat(jdbc.queryForObject(balance, Long.class, ACCOUNT)).isEqualTo(before);
        assertThat(ledger.lookup(ACCOUNT, reference, HOLDER).status()).isEqualTo("UNKNOWN");
    }

    private String debit() {
        return ledger.apply(UUID.randomUUID(), "DEBIT", ACCOUNT, 30000, "USD", null, HOLDER).status();
    }
}
