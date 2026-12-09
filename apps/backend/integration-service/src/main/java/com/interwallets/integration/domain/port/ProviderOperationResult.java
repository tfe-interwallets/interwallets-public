package com.interwallets.integration.domain.port;

import com.interwallets.common.model.ProviderError;

/**
 * Outcome of a provider debit/credit operation.
 *
 * @param providerRef provider-side reference when accepted
 * @param accepted    whether the provider accepted the operation
 * @param error       normalised error when not accepted
 */
public record ProviderOperationResult(String providerRef, boolean accepted, ProviderError error) {
}
