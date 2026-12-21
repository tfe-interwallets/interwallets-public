package com.interwallets.integration.domain.port;

/**
 * The provider answered, but the payload breaks its contract (RNF-40, T-11): a missing field, an invalid currency, an
 * amount that does not parse, a page larger than requested. The data is discarded, never partially used.
 */
public final class MalformedProviderResponse extends ProviderReadException {

    public MalformedProviderResponse(String providerCode, String detail) {
        this(providerCode, detail, null);
    }

    public MalformedProviderResponse(String providerCode, String detail, Throwable cause) {
        this(providerCode, "malformed_response", detail, cause);
    }

    public static MalformedProviderResponse incomplete(String providerCode, String field) {
        return new MalformedProviderResponse(providerCode, "incomplete_response", "missing " + field, null);
    }

    private MalformedProviderResponse(String providerCode, String code, String detail, Throwable cause) {
        super(providerCode, code, providerCode + " answered a malformed payload: " + detail, cause);
    }
}
