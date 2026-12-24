package com.interwallets.integration.domain.port;

import com.interwallets.common.model.ProviderError;
import java.time.Instant;

/**
 * Outcome of a provider debit/credit operation.
 *
 * @param providerRef provider-side reference when accepted
 * @param accepted    whether the provider accepted the operation
 * @param error       normalised error when not accepted
 */
public record ProviderOperationResult(String providerRef, boolean accepted, ProviderError error) {

    /**
     * Rejected, non-retryable result for an operation the adapter does not implement.
     *
     * @param providerCode provider that rejects the operation
     * @param message      human-readable reason
     */
    public static ProviderOperationResult notImplemented(String providerCode, String message) {
        return new ProviderOperationResult(null, false,
                new ProviderError(providerCode, "NOT_IMPLEMENTED", message, false, Instant.now()));
    }
}
