package com.interwallets.transfer.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.interwallets.transfer.infrastructure.persistence.TransferIntentRepository;
import java.time.Clock;
import java.time.Instant;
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
        Flyway.configure().dataSource(ds).target("8").load().migrate();
        var jdbc = new JdbcTemplate(ds);
        UUID id = UUID.randomUUID();
        var key = new ReferenceKey(System.getenv("TRANSFER_REFERENCE_KEY"));
        jdbc.update("""
                INSERT INTO transfer_intent(id,subject,client_key,request_hash,source_provider,source_ref,
                    destination_provider,destination_ref,currency,cents,expires_at)
                VALUES (?, 'synthetic', gen_random_uuid(), repeat('a',64), 'sim-a','A-0001',
                    'sim-b','B10001','USD',100,now()+interval '5 minutes')
                """, id);
        var migration = new V9__protect_references(key);
        var flyway = Flyway.configure().dataSource(ds).javaMigrations(migration).load();
        flyway.migrate();
        assertThat(flyway.migrate().migrationsExecuted).isZero();
        var config = new ReferenceConfiguration();
        config.verifyReferenceKey(key, jdbc).afterSingletonsInstantiated();
        assertThatThrownBy(() -> config.referenceKey("")).isInstanceOf(IllegalArgumentException.class);
        var other = new ReferenceKey(UUID.randomUUID().toString().replace("-", "").repeat(2));
        assertThatThrownBy(() -> config.verifyReferenceKey(other, jdbc).afterSingletonsInstantiated())
                .isInstanceOf(IllegalStateException.class);
        var repo = new TransferIntentRepository(jdbc, key, Clock.systemUTC());
        var intent = repo.find(id, "synthetic").orElseThrow();
        assertThat(intent.sourceRef()).isEqualTo(repo.fingerprint(id, "source", "A-0001"))
                .isNotEqualTo(repo.fingerprint(id, "destination", "A-0001"))
                .isNotEqualTo(repo.fingerprint(UUID.randomUUID(), "source", "A-0001"));
        assertThat(intent.destinationRef()).isEqualTo(repo.fingerprint(id, "destination", "B10001"));
        assertThat(repo.purgeExpiredAt(Instant.EPOCH)).isZero();
        assertThat(repo.purgeExpiredAt(intent.expiresAt())).isOne();
        assertThat(repo.find(id, "synthetic")).isEmpty();
    }
}
