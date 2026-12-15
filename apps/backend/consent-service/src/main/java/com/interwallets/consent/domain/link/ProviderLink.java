package com.interwallets.consent.domain.link;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Link between a user and a provider. The status only changes through the transition methods, which reject
 * transitions that the current status does not allow.
 */
@Entity
@Table(name = "provider_link")
public class ProviderLink {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    /** Keycloak {@code sub} claim, stored as text. There is deliberately no FK to a users table. */
    @Column(name = "user_sub", nullable = false)
    private String userSub;

    @Column(name = "provider_code", nullable = false, length = 64)
    private String providerCode;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private ProviderLinkStatus status;

    @Column(name = "linked_at", nullable = false)
    private Instant linkedAt;

    @Column(name = "revoked_at")
    private Instant revokedAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(nullable = false)
    private long version;

    protected ProviderLink() {
        // JPA
    }

    private ProviderLink(String userSub, String providerCode, Instant now) {
        this.userSub = Objects.requireNonNull(userSub, "userSub");
        this.providerCode = Objects.requireNonNull(providerCode, "providerCode");
        this.status = ProviderLinkStatus.LINKED;
        this.linkedAt = now;
        this.updatedAt = now;
    }

    public static ProviderLink create(String userSub, String providerCode, Instant now) {
        return new ProviderLink(userSub, providerCode, now);
    }

    /** LINKED or EXPIRED → REVOKED. */
    public void revoke(Instant now) {
        if (status == ProviderLinkStatus.REVOKED) {
            throw new InvalidLinkTransitionException(status, "revoke");
        }
        status = ProviderLinkStatus.REVOKED;
        revokedAt = now;
        updatedAt = now;
    }

    /** LINKED → EXPIRED, when the current consent ran out. */
    public void expire(Instant now) {
        if (status != ProviderLinkStatus.LINKED) {
            throw new InvalidLinkTransitionException(status, "expire");
        }
        status = ProviderLinkStatus.EXPIRED;
        updatedAt = now;
    }

    /**
     * LINKED → EXPIRED when the current consent is no longer active (A-05, T-18). Returns {@code true} only when
     * this call performed the transition, so the caller can audit it. Any other status is left untouched.
     */
    public boolean expireIfLapsed(boolean consentActive, Instant now) {
        if (status == ProviderLinkStatus.LINKED && !consentActive) {
            expire(now);
            return true;
        }
        return false;
    }

    /** EXPIRED → LINKED after a new consent is granted. A LINKED link stays LINKED. */
    public void reactivate(Instant now) {
        if (status == ProviderLinkStatus.REVOKED) {
            throw new InvalidLinkTransitionException(status, "reactivate");
        }
        status = ProviderLinkStatus.LINKED;
        updatedAt = now;
    }

    public UUID getId() {
        return id;
    }

    public String getUserSub() {
        return userSub;
    }

    public String getProviderCode() {
        return providerCode;
    }

    public ProviderLinkStatus getStatus() {
        return status;
    }

    public Instant getLinkedAt() {
        return linkedAt;
    }

    public Instant getRevokedAt() {
        return revokedAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
