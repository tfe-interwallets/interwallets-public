package com.interwallets.consent.api.internal;

import com.interwallets.consent.application.model.ActiveAccount;

/**
 * Account as the internal API returns it. Unlike the public {@code AccountView}, it carries
 * {@code externalAccountId}, which query-service and transfer-service need to reach integration-service.
 * Never exposed through the gateway ({@code /internal/**} is denied there).
 */
public record InternalAccountView(
        String id,
        String externalAccountId,
        String providerCode,
        String providerName,
        String currency,
        String maskedRef) {

    public static InternalAccountView of(ActiveAccount account) {
        return new InternalAccountView(
                account.id().toString(),
                account.externalAccountId(),
                account.providerCode(),
                account.providerName(),
                account.currency(),
                account.maskedRef());
    }
}
