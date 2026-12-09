package com.interwallets.integration.domain.port;

import com.interwallets.integration.domain.AuthMode;

/** Capability advertised by a provider, independent of its persistence row. */
public record ProviderCapabilityDescriptor(
        String resource,
        String operation,
        boolean supported,
        AuthMode authMode) {
}
