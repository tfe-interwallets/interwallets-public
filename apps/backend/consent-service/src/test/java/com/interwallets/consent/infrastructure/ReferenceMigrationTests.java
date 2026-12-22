package com.interwallets.consent.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.interwallets.common.model.Account;
import com.interwallets.consent.domain.account.LinkedAccount;
import org.springframework.dao.DuplicateKeyException;
import com.interwallets.common.security.ReferenceKey;
import java.util.UUID;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

@Testcontainers(disabledWithoutDocker = true)
class ReferenceMigrationTests {
    @Container
    static final PostgreSQLContainer DB = new PostgreSQLContainer("postgres:17-alpine");

    @Test
    void protectsExistingRowsAndRejectsWrongKeys() throws Exception {
        var ds = new DriverManagerDataSource(DB.getJdbcUrl(), DB.getUsername(), DB.getPassword());
        Flyway.configure().dataSource(ds).target("3").load().migrate();
        var jdbc = new JdbcTemplate(ds);
        UUID id = UUID.randomUUID();
        var key = new ReferenceKey(System.getenv("CONSENT_REFERENCE_KEY"));
        UUID link = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO provider_link(id,user_sub,provider_code,status,linked_at)
                VALUES (?, 'synthetic', 'sim-a', 'LINKED', now())
                """, link);
        jdbc.update("""
                INSERT INTO linked_account(id,link_id,external_account_id,currency,masked_ref)
                VALUES (?, ?, 'A-0001','USD','****0001')
                """, id, link);
        var refs = new ProtectedReferences(key);
        var migration = new V4__protect_references(key, refs);
        var flyway = Flyway.configure().dataSource(ds).javaMigrations(migration).load();
        flyway.migrate();
        assertThat(flyway.migrate().migrationsExecuted).isZero();
        var config = new ReferenceConfiguration();
        config.verifyReferenceKey(key, jdbc).afterSingletonsInstantiated();
        assertThatThrownBy(() -> config.referenceKey("")).isInstanceOf(IllegalArgumentException.class);
        var other = new ReferenceKey(UUID.randomUUID().toString().replace("-", "").repeat(2));
        assertThatThrownBy(() -> config.verifyReferenceKey(other, jdbc).afterSingletonsInstantiated())
                .isInstanceOf(IllegalStateException.class);
        var sample = new Account("A-0001", "sim-a", "USD", "****0001");
        var sealed = jdbc.queryForObject("SELECT reference_ciphertext FROM linked_account", byte[].class);
        String index = refs.index(link, sample.externalAccountId());
        assertThat(jdbc.queryForObject("SELECT reference_index FROM linked_account", String.class)).isEqualTo(index);
        assertThat(refs.reveal(new LinkedAccount(id, link, sample, sealed, index))).isEqualTo("A-0001");
        assertThat(refs.seal(id, link, "A-0001")).isNotEqualTo(sealed);
        assertThat(refs.index(UUID.randomUUID(), "A-0001")).isNotEqualTo(index);
        assertThatThrownBy(() -> refs.reveal(new LinkedAccount(UUID.randomUUID(), link, sample, sealed, index)))
                .isInstanceOf(IllegalStateException.class);
        sealed[sealed.length - 1] ^= 1;
        assertThatThrownBy(() -> refs.reveal(new LinkedAccount(id, link, sample, sealed, index)))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> jdbc.update("""
                INSERT INTO linked_account(id,link_id,reference_ciphertext,reference_index,currency,masked_ref)
                SELECT gen_random_uuid(),link_id,reference_ciphertext,reference_index,currency,masked_ref FROM linked_account
                """)).isInstanceOf(DuplicateKeyException.class);
    }
}
