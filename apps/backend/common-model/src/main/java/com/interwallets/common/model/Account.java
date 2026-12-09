package com.interwallets.common.model;

/**
 * Account as exposed by an external wallet provider.
 *
 * @param externalAccountId provider-side account identifier (format varies per provider)
 * @param providerCode      provider code, for example {@code sim-a}
 * @param currency          ISO 4217 currency code
 * @param maskedRef         display-safe reference, for example {@code ****1234}
 */
public record Account(
        String externalAccountId,
        String providerCode,
        String currency,
        String maskedRef) {
}
