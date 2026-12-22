package com.interwallets.audit;

import static org.assertj.core.api.Assertions.assertThat;

import com.interwallets.audit.infrastructure.messaging.AuditEventPayload;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/** C2 (RNF-41, T-05): {@code audit.events} never stores a full account identifier. */
@SpringBootTest(properties = {
        "eureka.client.enabled=false",
        "spring.cloud.function.definition=",
        "app.audit.events-enabled=true"})
@Testcontainers(disabledWithoutDocker = true)
class GenericAuditEventTests {

    @Container
    static final PostgreSQLContainer DB = new PostgreSQLContainer("postgres:17-alpine");

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", DB::getJdbcUrl);
        registry.add("spring.flyway.user", DB::getUsername);
        registry.add("spring.flyway.password", DB::getPassword);
    }

    @Autowired
    @Qualifier("auditEvents")
    Consumer<AuditEventPayload> auditEvents;

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void storesMaskedAccountRef() {
        String trace = UUID.randomUUID().toString();
        auditEvents.accept(event(trace, "account:A-0001", "ACCOUNT_LINKED"));

        Map<String, Object> row = jdbc.queryForMap("SELECT * FROM audit_event WHERE trace_id = ?", trace);
        assertThat(row.get("resource_ref")).isEqualTo("account:****0001");
        assertThat(row.values()).noneMatch(value -> value != null && value.toString().contains("A-0001"));
    }

    @Test
    void hashIgnoresHiddenDigits() {
        String trace = UUID.randomUUID().toString();
        Instant at = Instant.parse("2026-12-16T12:00:00Z");
        UUID user = UUID.randomUUID();
        auditEvents.accept(new AuditEventPayload(at, trace, user, "ACCOUNT_LINKED", "account:A-0001", "SUCCESS"));
        auditEvents.accept(new AuditEventPayload(at, trace, user, "ACCOUNT_LINKED", "account:B-0001", "SUCCESS"));

        assertThat(jdbc.queryForList("SELECT hash FROM audit_event WHERE trace_id = ?", String.class, trace))
                .hasSize(2)
                .containsOnly(jdbc.queryForObject(
                        "SELECT hash FROM audit_event WHERE trace_id = ? LIMIT 1", String.class, trace));
    }

    @Test
    void repeatedConsentDeliveryKeepsOneRowWithTheOriginalSubject() {
        UUID id = UUID.randomUUID();
        var event = new AuditEventPayload(Instant.now(), id.toString(), null, "consent.link.sim-a.READ",
                "link:" + UUID.randomUUID(), "created", id, "subject-1");
        auditEvents.accept(event);
        auditEvents.accept(event);
        assertThat(jdbc.queryForList("SELECT actor_sub FROM audit_event WHERE id = ?", String.class, id))
                .containsExactly("subject-1");
    }

    @Test
    @ExtendWith(OutputCaptureExtension.class)
    void discardsMalformedEvent(CapturedOutput output) {
        String trace = UUID.randomUUID().toString();
        auditEvents.accept(event(trace, "account:A-0001", null));
        assertThat(output.getAll()).contains("Discarding malformed audit event")
                .doesNotContain(trace, "account:A-0001");

        assertThat(jdbc.queryForObject("SELECT count(*) FROM audit_event WHERE trace_id = ?", Long.class, trace))
                .isZero();
    }

    private static AuditEventPayload event(String trace, String resourceRef, String action) {
        return new AuditEventPayload(Instant.now(), trace, UUID.randomUUID(), action, resourceRef, "SUCCESS");
    }
}
