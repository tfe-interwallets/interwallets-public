package com.interwallets.audit.infrastructure.persistence;

import com.interwallets.audit.domain.ResourceRefs;
import com.interwallets.audit.infrastructure.messaging.AuditEventPayload;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.Timestamp;
import java.util.HexFormat;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Append-only store for {@code audit.events}. The {@code resource_ref} is masked before anything
 * else, so the full account identifier never reaches the table or the hash. {@code prev_hash} stays
 * empty until the hash chain is implemented (C5).
 */
@Repository
public class AuditEventStore {

    private final JdbcTemplate jdbc;

    public AuditEventStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** The columns the table requires: {@code occurred_at}, {@code action} and {@code outcome}. */
    public static boolean isComplete(AuditEventPayload event) {
        return event != null && event.occurredAt() != null && !isBlank(event.action()) && !isBlank(event.outcome())
                && event.action().length() <= 128 && event.outcome().length() <= 32
                && (event.traceId() == null || event.traceId().length() <= 64)
                && (event.resourceRef() == null || event.resourceRef().length() <= 256)
                && (event.actorSub() == null || event.actorSub().length() <= 255)
                && (!event.action().startsWith("consent.") || (event.eventId() != null
                        && !isBlank(event.actorSub()) && event.resourceRef() != null
                        && event.resourceRef().startsWith("link:")));
    }

    public void append(AuditEventPayload event) {
        if (!isComplete(event)) {
            throw new IllegalArgumentException("occurredAt, action and outcome are required");
        }
        String resourceRef = ResourceRefs.mask(event.resourceRef());
        String hash = sha256(String.join("|",
                event.occurredAt().toString(),
                String.valueOf(event.traceId()),
                String.valueOf(event.userId()),
                String.valueOf(event.actorSub()),
                event.action(),
                String.valueOf(resourceRef),
                event.outcome()));
        UUID id = event.eventId() == null ? UUID.randomUUID() : event.eventId();
        jdbc.update("""
                INSERT INTO audit_event (id, occurred_at, trace_id, user_id, action, resource_ref, outcome, hash, actor_sub)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?) ON CONFLICT (id) DO NOTHING
                """, id, Timestamp.from(event.occurredAt()), event.traceId(), event.userId(),
                event.action(), resourceRef, event.outcome(), hash, event.actorSub());
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private static String sha256(String value) {
        try {
            return HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }
}
