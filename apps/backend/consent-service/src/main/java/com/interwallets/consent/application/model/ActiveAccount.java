package com.interwallets.consent.application.model;

import java.util.UUID;

/**
 * A linked account whose consent is active for the requested scope, as the internal API hands it to
 * query-service and transfer-service.
 *
 * @param id                id of the linked account in consent-service; the only account id the web sees (RNF-41)
 * @param externalAccountId provider's account number, needed by the callers to reach integration-service
 * @param providerCode      provider code ({@code sim-a}, {@code sim-b})
 * @param providerName      name shown to the user
 * @param currency          ISO 4217 currency code
 * @param maskedRef         display-safe reference, for example {@code ****0001}
 */
public record ActiveAccount(
        UUID id,
        String externalAccountId,
        String providerCode,
        String providerName,
        String currency,
        String maskedRef) {
}
