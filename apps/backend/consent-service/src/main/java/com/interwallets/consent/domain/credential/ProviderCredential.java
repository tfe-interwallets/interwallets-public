package com.interwallets.consent.domain.credential;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/**
 * Encrypted provider credentials. Tokens are stored as {@code bytea}; encryption/decryption is
 * intentionally not implemented in this skeleton (see TODO in README).
 */
@Entity
@Table(name = "provider_credential")
public class ProviderCredential {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "link_id", nullable = false, unique = true)
    private UUID linkId;

    @Column(name = "access_token_enc", nullable = false, columnDefinition = "bytea")
    private byte[] accessTokenEnc;

    @Column(name = "refresh_token_enc", columnDefinition = "bytea")
    private byte[] refreshTokenEnc;

    @Column(name = "key_id", length = 64)
    private String keyId;

    @Column(name = "expires_at")
    private Instant expiresAt;

    protected ProviderCredential() {
        // JPA
    }

    public UUID getId() {
        return id;
    }

    public UUID getLinkId() {
        return linkId;
    }

    public byte[] getAccessTokenEnc() {
        return accessTokenEnc;
    }

    public byte[] getRefreshTokenEnc() {
        return refreshTokenEnc;
    }

    public String getKeyId() {
        return keyId;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }
}
