package com.interwallets.integration.domain;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

@Entity
@Table(name = "provider_capability")
public class ProviderCapability {

    @EmbeddedId
    private ProviderCapabilityId id;

    @Column(nullable = false)
    private boolean supported;

    @Enumerated(EnumType.STRING)
    @Column(name = "auth_mode", nullable = false, length = 16)
    private AuthMode authMode;

    protected ProviderCapability() {
        // JPA
    }

    public ProviderCapabilityId getId() {
        return id;
    }

    public boolean isSupported() {
        return supported;
    }

    public AuthMode getAuthMode() {
        return authMode;
    }
}
