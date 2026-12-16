package com.interwallets.transfer.infrastructure.outbox;

import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;

/** Each operation is one atomic PostgreSQL statement. No row lock spans a Kafka call. */
class OutboxQueue {

    private static final String CLAIM = """
            WITH candidates AS (
                SELECT e.id
                FROM outbox_event e
                WHERE e.published_at IS NULL AND e.available_at <= ?
                  AND NOT EXISTS (
                      SELECT 1 FROM outbox_event previous
                      WHERE previous.aggregate_id = e.aggregate_id
                        AND previous.event_sequence < e.event_sequence
                        AND previous.published_at IS NULL
                  )
                ORDER BY e.available_at, e.created_at, e.id
                LIMIT ?
                FOR UPDATE OF e SKIP LOCKED
            )
            UPDATE outbox_event e
            SET lease_token = gen_random_uuid(), available_at = ?
            FROM candidates WHERE e.id = candidates.id
            RETURNING e.*
            """;

    private final JdbcTemplate jdbc;
    private final Clock clock;
    private final OutboxPolicy policy;

    OutboxQueue(JdbcTemplate jdbc, Clock clock, OutboxPolicy policy) {
        this.jdbc = jdbc;
        this.clock = clock;
        this.policy = policy;
    }

    List<OutboxDelivery> claim() {
        Instant now = clock.instant();
        return jdbc.query(CLAIM, (row, index) -> new OutboxDelivery(
                row.getObject("id", UUID.class),
                row.getObject("aggregate_id", UUID.class),
                row.getLong("event_sequence"),
                row.getString("type"),
                row.getTimestamp("created_at").toInstant(),
                row.getString("payload"),
                row.getObject("lease_token", UUID.class),
                row.getInt("failures")),
                Timestamp.from(now), policy.batchSize(), Timestamp.from(now.plus(policy.lease())));
    }

    // A slow previous send may have consumed most of the lease for the rest of the batch.
    boolean renew(OutboxDelivery event) {
        Instant now = clock.instant();
        return jdbc.update("""
                UPDATE outbox_event SET available_at = ?
                WHERE id = ? AND lease_token = ? AND published_at IS NULL AND available_at > ?
                """, Timestamp.from(now.plus(policy.lease())), event.id(), event.token(), Timestamp.from(now)) == 1;
    }

    boolean acknowledge(OutboxDelivery event) {
        return jdbc.update("""
                UPDATE outbox_event SET published_at = ?, lease_token = NULL
                WHERE id = ? AND lease_token = ? AND published_at IS NULL
                """, Timestamp.from(clock.instant()), event.id(), event.token()) == 1;
    }

    void retry(OutboxDelivery event) {
        Instant next = clock.instant().plus(policy.retryDelay(event.failures()));
        jdbc.update("""
                UPDATE outbox_event SET available_at = ?, lease_token = NULL, failures = failures + 1
                WHERE id = ? AND lease_token = ? AND published_at IS NULL
                """, Timestamp.from(next), event.id(), event.token());
    }
}
