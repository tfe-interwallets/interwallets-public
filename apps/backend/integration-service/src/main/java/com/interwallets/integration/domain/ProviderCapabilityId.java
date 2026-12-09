package com.interwallets.integration.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.Objects;

/** Composite key of {@code provider_capability}: provider + resource + operation. */
@Embeddable
public class ProviderCapabilityId implements Serializable {

    @Column(name = "provider_code", nullable = false, length = 64)
    private String providerCode;

    @Column(nullable = false, length = 64)
    private String resource;

    @Column(nullable = false, length = 64)
    private String operation;

    protected ProviderCapabilityId() {
        // JPA
    }

    public ProviderCapabilityId(String providerCode, String resource, String operation) {
        this.providerCode = providerCode;
        this.resource = resource;
        this.operation = operation;
    }

    public String getProviderCode() {
        return providerCode;
    }

    public String getResource() {
        return resource;
    }

    public String getOperation() {
        return operation;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof ProviderCapabilityId that)) {
            return false;
        }
        return Objects.equals(providerCode, that.providerCode)
                && Objects.equals(resource, that.resource)
                && Objects.equals(operation, that.operation);
    }

    @Override
    public int hashCode() {
        return Objects.hash(providerCode, resource, operation);
    }
}
