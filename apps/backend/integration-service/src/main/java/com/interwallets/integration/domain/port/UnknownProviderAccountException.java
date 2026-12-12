package com.interwallets.integration.domain.port;

/** The provider answered 404 for the account: it does not exist there. Not a provider failure (no retry, no CB). */
public final class UnknownProviderAccountException extends ProviderReadException {

    public UnknownProviderAccountException(String providerCode, String accountId) {
        super(providerCode, "account_not_found", "Account " + accountId + " is unknown to " + providerCode, null);
    }
}
