package com.interwallets.transfer.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.ColumnTransformer;

/**
 * Transactional outbox row. {@code payload} is stored as {@code jsonb} in PostgreSQL.
 */
@Entity
@Table(name = "outbox_event")
public class OutboxEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "aggregate_id", nullable = false)
    private UUID aggregateId;

    @Column(nullable = false, length = 64)
    private String type;

    @Column(nullable = false, columnDefinition = "jsonb")
    @ColumnTransformer(write = "cast(? as jsonb)")
    private String payload;

    @Column(name = "event_sequence", nullable = false)
    private long sequence;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "published_at")
    private Instant publishedAt;

    @Column(name = "available_at", nullable = false, updatable = false)
    private Instant availableAt;

    protected OutboxEvent() {
        // JPA
    }

    public static OutboxEvent transferCreated(UUID orderId, Instant now, String payload) {
        return of(orderId, "TransferCreated", 1, now, payload);
    }

    public static OutboxEvent of(UUID orderId, String type, long sequence, Instant now, String payload) {
        OutboxEvent event = new OutboxEvent();
        event.aggregateId = orderId;
        event.type = type;
        event.sequence = sequence;
        event.createdAt = now;
        event.availableAt = now;
        event.payload = payload;
        return event;
    }

    public long getSequence() {
        return sequence;
    }

    public UUID getId() {
        return id;
    }

    public UUID getAggregateId() {
        return aggregateId;
    }

    public String getType() {
        return type;
    }

    public String getPayload() {
        return payload;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getPublishedAt() {
        return publishedAt;
    }
}
