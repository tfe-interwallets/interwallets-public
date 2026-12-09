package com.interwallets.transfer.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

/** Composite key of {@code idempotency_record}: (user_id, idem_key). */
@Embeddable
public class IdempotencyKey implements Serializable {

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "idem_key", nullable = false, length = 128)
    private String idemKey;

    protected IdempotencyKey() {
        // JPA
    }

    public IdempotencyKey(UUID userId, String idemKey) {
        this.userId = userId;
        this.idemKey = idemKey;
    }

    public UUID getUserId() {
        return userId;
    }

    public String getIdemKey() {
        return idemKey;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof IdempotencyKey that)) {
            return false;
        }
        return Objects.equals(userId, that.userId) && Objects.equals(idemKey, that.idemKey);
    }

    @Override
    public int hashCode() {
        return Objects.hash(userId, idemKey);
    }
}
