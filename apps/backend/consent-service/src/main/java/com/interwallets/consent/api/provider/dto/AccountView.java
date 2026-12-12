package com.interwallets.consent.api.provider.dto;

import com.interwallets.consent.domain.account.LinkedAccount;

/**
 * A linked account as the public API shows it.
 *
 * @param id        id of the linked account in consent-service (never the provider's account number)
 * @param maskedRef display-safe reference, for example {@code ****0001} (RNF-41)
 */
public record AccountView(String id, String currency, String maskedRef) {

    public static AccountView of(LinkedAccount account) {
        return new AccountView(account.getId().toString(), account.getCurrency(), account.getMaskedRef());
    }
}
