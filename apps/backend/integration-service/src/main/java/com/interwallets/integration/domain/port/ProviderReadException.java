package com.interwallets.integration.domain.port;

/**
 * Failure of a provider read, already normalised by the adapter. The internal API maps each subtype to one HTTP
 * status: {@link UnknownProviderAccountException} 404, {@link ProviderUnavailableException} 503,
 * {@link MalformedProviderResponse} 502 and {@link ProviderCredentialsException} 502.
 */
public abstract sealed class ProviderReadException extends RuntimeException
        permits UnknownProviderAccountException,
                ProviderUnavailableException,
                MalformedProviderResponse,
                ProviderCredentialsException {

    private final String providerCode;
    private final String code;

    protected ProviderReadException(String providerCode, String code, String message, Throwable cause) {
        super(message, cause);
        this.providerCode = providerCode;
        this.code = code;
    }

    public String providerCode() {
        return providerCode;
    }

    /** Stable, provider-independent error code, for example {@code provider_unavailable}. */
    public String code() {
        return code;
    }
}
