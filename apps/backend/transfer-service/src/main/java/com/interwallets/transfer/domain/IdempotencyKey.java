package com.interwallets.transfer.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.Objects;

/** Composite key of {@code idempotency_record}: (user_sub, idem_key). */
@Embeddable
public class IdempotencyKey implements Serializable {

    @Column(name = "user_sub", nullable = false)
    private String userSub;

    @Column(name = "idem_key", nullable = false, length = 128)
    private String idemKey;

    protected IdempotencyKey() {
        // JPA
    }

    public IdempotencyKey(String userSub, String idemKey) {
        this.userSub = userSub;
        this.idemKey = idemKey;
    }

    public String getUserSub() {
        return userSub;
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
        return Objects.equals(userSub, that.userSub) && Objects.equals(idemKey, that.idemKey);
    }

    @Override
    public int hashCode() {
        return Objects.hash(userSub, idemKey);
    }
}
