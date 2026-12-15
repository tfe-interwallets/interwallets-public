package com.interwallets.integration.domain.port;

/**
 * The provider rejected our credentials (401/403). Unlike a missing account (404) this is a failure of the
 * provider integration itself, so it is reported as 502 and counted by the circuit breaker. The message never
 * carries secrets or the provider's external account id (RNF-41).
 */
public final class ProviderCredentialsException extends ProviderReadException {

    public ProviderCredentialsException(String providerCode) {
        super(
                providerCode,
                "provider_credentials_rejected",
                providerCode + " rejected the configured credentials",
                null);
    }
}
