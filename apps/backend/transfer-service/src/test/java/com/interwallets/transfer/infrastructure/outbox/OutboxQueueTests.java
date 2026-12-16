package com.interwallets.transfer.infrastructure.outbox;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

@Testcontainers(disabledWithoutDocker = true)
class OutboxQueueTests {

    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17-alpine");

    private static JdbcTemplate jdbc;

    private final Clock clock = mock(Clock.class);
    private final OutboxPolicy policy = new OutboxPolicy(
            2, Duration.ofMinutes(1), Duration.ofSeconds(5), Duration.ofSeconds(20));
    private Instant now = Instant.parse("2026-12-14T12:00:00Z");
    private OutboxQueue queue;

    @BeforeAll
    static void migrate() {
        var dataSource = new DriverManagerDataSource(
                POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
        Flyway.configure().dataSource(dataSource).load().migrate();
        jdbc = new JdbcTemplate(dataSource);
    }

    @BeforeEach
    void setUp() {
        jdbc.execute("TRUNCATE outbox_event");
        when(clock.instant()).thenAnswer(invocation -> now);
        queue = new OutboxQueue(jdbc, clock, policy);
    }

    @Test
    void anExpiredWorkerCannotConfirmOrRescheduleAnotherWorkersEvent() {
        insert(UUID.randomUUID(), 1);
        var original = queue.claim().getFirst();
        now = now.plusSeconds(61);
        assertThat(queue.renew(original)).isFalse();

        var replacement = queue.claim().getFirst();
        assertThat(replacement.id()).isEqualTo(original.id());
        assertThat(replacement.token()).isNotEqualTo(original.token());
        assertThat(queue.acknowledge(original)).isFalse();
        queue.retry(original);
        assertThat(queue.acknowledge(replacement)).isTrue();
        assertThat(queue.claim()).isEmpty();
    }

    @Test
    void backoffBlocksOnlyTheAffectedOrderAndStopsGrowingAtTheCap() {
        UUID blocked = UUID.randomUUID();
        insert(blocked, 1);
        insert(blocked, 2);
        var first = queue.claim().getFirst();

        for (long delay : new long[] {5, 10, 20, 20}) {
            queue.retry(first);
            UUID other = UUID.randomUUID();
            insert(other, 1);
            var available = queue.claim();
            assertThat(available).extracting(OutboxDelivery::orderId).containsExactly(other);
            assertThat(queue.acknowledge(available.getFirst())).isTrue();

            now = now.plusSeconds(delay - 1);
            assertThat(queue.claim()).isEmpty();
            now = now.plusSeconds(1);
            var retry = queue.claim();
            assertThat(retry).extracting(OutboxDelivery::id).containsExactly(first.id());
            first = retry.getFirst();
        }
        assertThat(queue.acknowledge(first)).isTrue();
        assertThat(queue.claim()).extracting(OutboxDelivery::sequence).containsExactly(2L);
    }

    @Test
    void concurrentBatchesHaveDisjointLeasesAndRespectTheBatchLimit() {
        for (int i = 0; i < 3; i++) {
            insert(UUID.randomUUID(), 1);
        }

        var batch = queue.claim();
        var other = queue.claim();

        assertThat(batch).hasSize(2);
        assertThat(other).hasSize(1);
        assertThat(batch).extracting(OutboxDelivery::id).doesNotContain(other.getFirst().id());
        assertThat(queue.claim()).isEmpty();
    }

    private void insert(UUID orderId, long sequence) {
        jdbc.update("""
                INSERT INTO outbox_event (id, aggregate_id, event_sequence, type, payload, created_at, available_at)
                VALUES (?, ?, ?, 'TransferCreated', '{}', ?, ?)
                """, UUID.randomUUID(), orderId, sequence, java.sql.Timestamp.from(now), java.sql.Timestamp.from(now));
    }
}
