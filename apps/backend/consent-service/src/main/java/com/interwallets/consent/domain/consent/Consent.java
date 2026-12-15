package com.interwallets.consent.domain.consent;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Consent granted for one link, with a scope (RF-49) and an expiry (RF-05). A link can accumulate several
 * consents over time (renewals, scope changes); the current one is the most recent that is not revoked.
 */
@Entity
@Table(name = "consent")
public class Consent {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "link_id", nullable = false)
    private UUID linkId;

    @Enumerated(EnumType.STRING)
    @Column(name = "scopes", nullable = false, length = 16)
    private ConsentScope scopes;

    @Column(name = "granted_at", nullable = false)
    private Instant grantedAt;

    @Column(name = "expires_at")
    private Instant expiresAt;

    @Column(name = "revoked_at")
    private Instant revokedAt;

    protected Consent() {
        // JPA
    }

    private Consent(UUID linkId, ConsentScope scope, Instant grantedAt, Instant expiresAt) {
        this.linkId = Objects.requireNonNull(linkId, "linkId");
        this.scopes = Objects.requireNonNull(scope, "scope");
        this.grantedAt = grantedAt;
        this.expiresAt = expiresAt;
    }

    public static Consent grant(UUID linkId, ConsentScope scope, Instant now, Duration ttl) {
        return new Consent(linkId, scope, now, now.plus(ttl));
    }

    /** Idempotent: a consent that is already revoked keeps its first revocation time. */
    public void revoke(Instant now) {
        if (revokedAt == null) {
            revokedAt = now;
        }
    }

    /** Not revoked and not expired at {@code now}. */
    public boolean isActiveAt(Instant now) {
        return revokedAt == null && (expiresAt == null || expiresAt.isAfter(now));
    }

    /**
     * Active at {@code now} and its scope covers {@code required} ({@code TRANSFER} covers {@code READ}). This is
     * the aggregate invariant used both to authorize reads and to decide whether a new link is a no-op (A-05).
     */
    public boolean authorizes(ConsentScope required, Instant now) {
        return isActiveAt(now) && scopes.covers(required);
    }

    public UUID getId() {
        return id;
    }

    public UUID getLinkId() {
        return linkId;
    }

    public ConsentScope getScopes() {
        return scopes;
    }

    public Instant getGrantedAt() {
        return grantedAt;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public Instant getRevokedAt() {
        return revokedAt;
    }
}
