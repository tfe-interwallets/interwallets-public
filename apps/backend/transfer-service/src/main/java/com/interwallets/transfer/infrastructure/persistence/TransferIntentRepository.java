package com.interwallets.transfer.infrastructure.persistence;

import com.interwallets.common.security.ReferenceKey;
import com.interwallets.transfer.domain.TransferIntent;
import java.time.Clock;
import java.time.Instant;
import org.springframework.scheduling.annotation.Scheduled;
import java.sql.Timestamp;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class TransferIntentRepository {
    private final JdbcTemplate jdbc;

    private final ReferenceKey key;

    private final Clock clock;

    public TransferIntentRepository(JdbcTemplate jdbc, ReferenceKey key, Clock clock) {
        this.clock = clock;
        this.key = key;
        this.jdbc = jdbc;
    }

    public String fingerprint(UUID id, String side, String reference) {
        return key.fingerprint("transfer/" + id + "/" + side, reference);
    }

    @Scheduled(fixedDelay = 60000, initialDelay = 60000)
    public void purgeExpired() {
        purgeExpiredAt(clock.instant());
    }

    public int purgeExpiredAt(Instant cutoff) {
        return jdbc.update("DELETE FROM transfer_intent WHERE consumed_by IS NULL AND expires_at <= ?",
                Timestamp.from(cutoff));
    }

    public void save(TransferIntent intent) {
        jdbc.update("""
                INSERT INTO transfer_intent (id, subject, client_key, request_hash, source_provider,
                    source_mac, destination_provider, destination_mac, currency, cents, expires_at, resume_order)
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
                        rs.getString("request_hash"), rs.getString("source_provider"), rs.getString("source_mac"),
                        rs.getString("destination_provider"), rs.getString("destination_mac"),
                        rs.getString("currency"), rs.getLong("cents"), rs.getTimestamp("expires_at").toInstant(),
                        rs.getObject("resume_order", UUID.class), rs.getObject("consumed_by", UUID.class)), id, subject).stream().findFirst();
    }

    public void consume(UUID id, UUID order) {
        if (jdbc.update("UPDATE transfer_intent SET consumed_by = ?, source_mac = NULL, destination_mac = NULL "
                + "WHERE id = ? AND consumed_by IS NULL",
                order, id) != 1) {
            throw new IllegalStateException("Intent already consumed");
        }
    }
}
