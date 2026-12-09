package com.interwallets.consent.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "provider_link")
public class ProviderLink {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    /** Keycloak {@code sub} claim. There is deliberately no FK to a users table. */
    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "provider_code", nullable = false, length = 64)
    private String providerCode;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private ProviderLinkStatus status;

    @Column(name = "linked_at", nullable = false)
    private Instant linkedAt;

    @Column(name = "revoked_at")
    private Instant revokedAt;

    protected ProviderLink() {
        // JPA
    }

    public UUID getId() {
        return id;
    }

    public UUID getUserId() {
        return userId;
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
}
