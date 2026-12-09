package com.interwallets.common.model;

import java.time.Instant;

/**
 * Normalised provider failure. Adapters translate provider-specific payloads into this shape.
 *
 * @param providerCode provider code
 * @param code         stable, provider-independent error code
 * @param message      human-readable description without secrets
 * @param retryable    whether a retry could eventually succeed
 * @param occurredAt   instant at which the failure was observed
 */
public record ProviderError(
        String providerCode,
        String code,
        String message,
        boolean retryable,
        Instant occurredAt) {
}
