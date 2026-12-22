package com.interwallets.audit.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.startsWith;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.interwallets.audit.infrastructure.messaging.AuditEventPayload;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.HexFormat;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.jdbc.core.JdbcTemplate;

class AuditEventStoreTests {

    private static final Instant OCCURRED_AT = Instant.parse("2026-12-20T12:34:56Z");

    @Test
    void rejectsMissingRequiredFieldsAndBlankValues() {
        assertThat(AuditEventStore.isComplete(null)).isFalse();
        assertThat(AuditEventStore.isComplete(event(null, "action", "success", null, null, null, null)))
                .isFalse();
        assertThat(AuditEventStore.isComplete(event(OCCURRED_AT, null, "success", null, null, null, null)))
                .isFalse();
        assertThat(AuditEventStore.isComplete(event(OCCURRED_AT, " ", "success", null, null, null, null)))
                .isFalse();
        assertThat(AuditEventStore.isComplete(event(OCCURRED_AT, "action", null, null, null, null, null)))
                .isFalse();
        assertThat(AuditEventStore.isComplete(event(OCCURRED_AT, "action", "\t", null, null, null, null)))
                .isFalse();
    }

    @Test
    void rejectsValuesThatExceedTheirColumnLengths() {
        assertThat(AuditEventStore.isComplete(event(OCCURRED_AT, "a".repeat(129), "success", null, null, null, null)))
                .isFalse();
        assertThat(AuditEventStore.isComplete(event(OCCURRED_AT, "action", "o".repeat(33), null, null, null, null)))
                .isFalse();
        assertThat(AuditEventStore.isComplete(event(OCCURRED_AT, "action", "success", "t".repeat(65), null, null, null)))
                .isFalse();
        assertThat(AuditEventStore.isComplete(event(OCCURRED_AT, "action", "success", null, "r".repeat(257), null, null)))
                .isFalse();
        assertThat(AuditEventStore.isComplete(
                event(OCCURRED_AT, "action", "success", null, null, "s".repeat(256), null)))
                .isFalse();

        assertThat(AuditEventStore.isComplete(event(
                OCCURRED_AT, "a".repeat(128), "o".repeat(32), "t".repeat(64), "r".repeat(256),
                "s".repeat(255), null)))
                .isTrue();
    }

    @Test
    void consentEventsRequireAnEventIdActorAndLinkReference() {
        assertThat(AuditEventStore.isComplete(
                event(OCCURRED_AT, "consent.link.sim-a.READ", "created", null, "link:123", "subject", null)))
                .isFalse();
        assertThat(AuditEventStore.isComplete(
                event(OCCURRED_AT, "consent.link.sim-a.READ", "created", null, "link:123", " ", UUID.randomUUID())))
                .isFalse();
        assertThat(AuditEventStore.isComplete(
                event(OCCURRED_AT, "consent.link.sim-a.READ", "created", null, null, "subject", UUID.randomUUID())))
                .isFalse();
        assertThat(AuditEventStore.isComplete(
                event(OCCURRED_AT, "consent.link.sim-a.READ", "created", null, "account:123", "subject",
                        UUID.randomUUID())))
                .isFalse();

        assertThat(AuditEventStore.isComplete(
                event(OCCURRED_AT, "consent.link.sim-a.READ", "created", null, "link:123", "subject",
                        UUID.randomUUID())))
                .isTrue();
    }

    @Test
    void genericEventsMayOmitOptionalMetadata() {
        assertThat(AuditEventStore.isComplete(
                event(OCCURRED_AT, "ACCOUNT_LINKED", "SUCCESS", null, null, null, null)))
                .isTrue();
        assertThat(AuditEventStore.isComplete(
                new AuditEventPayload(OCCURRED_AT, null, null, "ACCOUNT_LINKED", null, "SUCCESS")))
                .isTrue();
    }

    @Test
    void appendStoresOnlyTheMaskedReferenceAndHashesTheStoredValues() throws Exception {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        AuditEventStore store = new AuditEventStore(jdbc);
        UUID userId = UUID.fromString("77bb0bcf-c676-453e-b20f-9f31d6ce9ac1");
        String traceId = "trace-123";
        var event = new AuditEventPayload(
                OCCURRED_AT, traceId, userId, "ACCOUNT_LINKED", "account:A-0001", "SUCCESS");

        store.append(event);

        ArgumentCaptor<Object[]> values = ArgumentCaptor.forClass(Object[].class);
        verify(jdbc).update(startsWith("INSERT INTO audit_event"), values.capture());
        Object[] inserted = values.getValue();
        assertThat(inserted[0]).isInstanceOf(UUID.class);
        assertThat(inserted[1]).isEqualTo(java.sql.Timestamp.from(OCCURRED_AT));
        assertThat(inserted[5]).isEqualTo("account:****0001");
        assertThat(inserted[5].toString()).doesNotContain("A-0001");
        String canonical = String.join("|", OCCURRED_AT.toString(), traceId, userId.toString(), "null",
                "ACCOUNT_LINKED", "account:****0001", "SUCCESS");
        String expectedHash = HexFormat.of().formatHex(
                MessageDigest.getInstance("SHA-256").digest(canonical.getBytes(StandardCharsets.UTF_8)));
        assertThat(inserted[7]).isEqualTo(expectedHash);
    }

    @Test
    void appendPreservesAnEventIdWhenOneIsProvided() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        AuditEventStore store = new AuditEventStore(jdbc);
        UUID eventId = UUID.fromString("f1e5d620-b3b7-4af0-9560-6a66f6bf8c52");
        var event = new AuditEventPayload(
                OCCURRED_AT, "trace-2", null, "ACCOUNT_LINKED", null, "SUCCESS", eventId, null);

        store.append(event);

        ArgumentCaptor<Object[]> values = ArgumentCaptor.forClass(Object[].class);
        verify(jdbc).update(startsWith("INSERT INTO audit_event"), values.capture());
        assertThat(values.getValue()[0]).isEqualTo(eventId);
    }

    @Test
    void appendRejectsIncompleteEventsBeforeWritingToTheDatabase() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        AuditEventStore store = new AuditEventStore(jdbc);

        assertThatThrownBy(() -> store.append(null)).isInstanceOf(IllegalArgumentException.class);

        verify(jdbc, never()).update(startsWith("INSERT INTO audit_event"), org.mockito.ArgumentMatchers.<Object[]>any());
    }

    private static AuditEventPayload event(
            Instant occurredAt, String action, String outcome, String traceId, String resourceRef,
            String actorSub, UUID eventId) {
        return new AuditEventPayload(
                occurredAt, traceId, null, action, resourceRef, outcome, eventId, actorSub);
    }
}
