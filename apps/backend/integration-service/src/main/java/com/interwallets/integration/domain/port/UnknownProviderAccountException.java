package com.interwallets.integration.domain.port;

/**
 * The provider answered 404 for the account: it does not exist there. Not a provider failure (no retry, no CB). The
 * message never carries the provider's external account id (RNF-41).
 */
public final class UnknownProviderAccountException extends ProviderReadException {

    public UnknownProviderAccountException(String providerCode) {
        super(providerCode, "account_not_found", "Account is unknown to " + providerCode, null);
    }
}
