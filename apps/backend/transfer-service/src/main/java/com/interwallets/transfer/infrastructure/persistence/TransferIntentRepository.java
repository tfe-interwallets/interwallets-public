package com.interwallets.transfer.infrastructure.persistence;

import com.interwallets.transfer.domain.TransferIntent;
import java.sql.Timestamp;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class TransferIntentRepository {
    private final JdbcTemplate jdbc;

    public TransferIntentRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void save(TransferIntent intent) {
        jdbc.update("""
                INSERT INTO transfer_intent (id, subject, client_key, request_hash, source_provider,
                    source_ref, destination_provider, destination_ref, currency, cents, expires_at, resume_order)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """, intent.id(), intent.subject(), intent.key(), intent.hash(), intent.sourceProvider(),
                intent.sourceRef(), intent.destinationProvider(), intent.destinationRef(), intent.currency(),
                intent.cents(), Timestamp.from(intent.expiresAt()), intent.resumeOrder());
    }

    public Optional<TransferIntent> lock(UUID id, String subject) {
        return read(id, subject, true);
    }

    public Optional<TransferIntent> find(UUID id, String subject) {
        return read(id, subject, false);
    }

    private Optional<TransferIntent> read(UUID id, String subject, boolean lock) {
        String sql = "SELECT * FROM transfer_intent WHERE id = ? AND subject = ?";
        return jdbc.query(lock ? sql + " FOR UPDATE" : sql,
                (rs, row) -> new TransferIntent(id, subject, rs.getObject("client_key", UUID.class),
                        rs.getString("request_hash"), rs.getString("source_provider"), rs.getString("source_ref"),
                        rs.getString("destination_provider"), rs.getString("destination_ref"),
                        rs.getString("currency"), rs.getLong("cents"), rs.getTimestamp("expires_at").toInstant(),
                        rs.getObject("resume_order", UUID.class), rs.getObject("consumed_by", UUID.class)), id, subject).stream().findFirst();
    }

    public void consume(UUID id, UUID order) {
        if (jdbc.update("UPDATE transfer_intent SET consumed_by = ? WHERE id = ? AND consumed_by IS NULL",
                order, id) != 1) {
            throw new IllegalStateException("Intent already consumed");
        }
    }
}
