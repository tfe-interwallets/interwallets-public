package com.interwallets.audit.infrastructure.persistence;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public class TransferAuditStore {
    private final JdbcTemplate jdbc;

    public TransferAuditStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional
    public boolean append(UUID event, UUID order, long sequence, Instant at, UUID correlation,
            String type, String status, String digest) {
        int written = jdbc.update("""
                INSERT INTO audit_event (id, occurred_at, trace_id, action, resource_ref, outcome, hash, event_sequence)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?) ON CONFLICT DO NOTHING
                """, event, Timestamp.from(at), correlation.toString(), type, order.toString(), status, digest, sequence);
        return written == 1 || Boolean.TRUE.equals(jdbc.queryForObject(
                "SELECT EXISTS (SELECT 1 FROM audit_event WHERE id = ? AND hash = ?)", Boolean.class, event, digest));
    }
}
