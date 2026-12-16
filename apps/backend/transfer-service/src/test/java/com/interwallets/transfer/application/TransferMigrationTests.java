package com.interwallets.transfer.application;

import static com.interwallets.transfer.domain.LegType.COMPENSATION;
import static com.interwallets.transfer.domain.LegType.CREDIT;
import static com.interwallets.transfer.domain.LegType.DEBIT;
import static org.assertj.core.api.Assertions.assertThat;

import com.interwallets.transfer.domain.ProviderResult;
import com.interwallets.transfer.infrastructure.recovery.VerificationJob;
import java.util.UUID;
import org.junit.jupiter.api.Test;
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
        "spring.flyway.baseline-on-migrate=true",
        "eureka.client.enabled=false",
        "spring.cloud.function.definition=",
        "app.transfer.mock-enabled=false",
        "app.transfer.verification.enabled=true",
        "app.transfer.verification.poll-interval=1h"
})
@Testcontainers(disabledWithoutDocker = true)
@Import(WalletSimulator.class)
class TransferMigrationTests {

    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17-alpine")
            .withInitScripts("db/migration/V1__init.sql", "fixtures/pending-orders.sql");

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Test
    void recoversLegacyCreditsByReferenceWithoutReissuingPayments(
            @Autowired JdbcTemplate jdbc,
            @Autowired WalletSimulator wallet,
            @Autowired TransferExecutionService execution,
            @Autowired VerificationJob job) {
        wallet.reset();
        // Use the test provider's current linked accounts without changing the original leg IDs.
        jdbc.update("UPDATE transfer_order SET user_sub = ?, source_account_id = ?, dest_account_id = ?",
                wallet.owner, wallet.source, wallet.destination);
        var orders = jdbc.queryForList("""
                SELECT order_id FROM transfer_leg WHERE type = 'CREDIT' ORDER BY order_id
                """, UUID.class);
        assertThat(orders).hasSize(2);
        jdbc.queryForList("SELECT id FROM transfer_leg WHERE type = 'CREDIT'", UUID.class)
                .forEach(id -> wallet.resolve(id, ProviderResult.confirmed("receipt-" + id)));

        execution.check(wallet.owner, orders.getFirst());
        assertThat(wallet.lookups()).isOne();
        job.runDueChecks();
        assertThat(wallet.lookups()).isEqualTo(2);
        assertThat(wallet.calls(DEBIT)).isZero();
        assertThat(wallet.calls(CREDIT)).isZero();
        assertThat(wallet.calls(COMPENSATION)).isZero();
        assertThat(jdbc.queryForList("SELECT status FROM transfer_order WHERE next_check_at IS NULL", String.class))
                .containsExactlyInAnyOrder("COMPLETED", "COMPLETED", "PENDING_VERIFICATION", "REJECTED");
        assertThat(jdbc.queryForList("""
                SELECT aggregate_id FROM outbox_event WHERE type = 'TransferCompleted' AND event_sequence = 1
                """, UUID.class)).containsExactlyInAnyOrderElementsOf(orders);
    }
}
