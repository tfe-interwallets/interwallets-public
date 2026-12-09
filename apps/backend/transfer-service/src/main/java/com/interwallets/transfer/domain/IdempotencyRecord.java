package com.interwallets.transfer.domain;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.util.UUID;

@Entity
@Table(name = "idempotency_record")
public class IdempotencyRecord {

    @EmbeddedId
    private IdempotencyKey id;

    @Column(name = "request_hash", nullable = false, length = 128)
    private String requestHash;

    @Column(name = "order_id", nullable = false, unique = true)
    private UUID orderId;

    protected IdempotencyRecord() {
        // JPA
    }

    public IdempotencyKey getId() {
        return id;
    }

    public String getRequestHash() {
        return requestHash;
    }

    public UUID getOrderId() {
        return orderId;
    }
}
