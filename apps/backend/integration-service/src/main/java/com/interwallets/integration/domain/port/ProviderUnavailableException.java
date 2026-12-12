package com.interwallets.integration.domain.port;

/**
 * The provider did not answer in time, answered 5xx or the circuit is open. Reads may be retried (RF-18: the query
 * then shows the provider as unavailable, never as zero).
 */
public final class ProviderUnavailableException extends ProviderReadException {

    public ProviderUnavailableException(String providerCode, String code, String message, Throwable cause) {
        super(providerCode, code, message, cause);
    }
}
