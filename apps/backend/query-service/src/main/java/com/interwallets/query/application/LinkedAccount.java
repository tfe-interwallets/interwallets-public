package com.interwallets.query.application;

/**
 * An account with an active READ consent, as consent-service lists it ({@code /internal/consent/accounts}).
 *
 * @param id                id of the linked account in consent-service: the only account id the web sees (RNF-41)
 * @param externalAccountId provider account number, used only to call integration-service
 */
public record LinkedAccount(
        String id,
        String externalAccountId,
        String providerCode,
        String providerName,
        String currency,
        String maskedRef) {
}
