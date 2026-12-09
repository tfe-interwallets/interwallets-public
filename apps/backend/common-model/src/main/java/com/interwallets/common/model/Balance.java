package com.interwallets.common.model;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Account balance reported by a provider.
 *
 * @param externalAccountId provider-side account identifier
 * @param providerCode      provider code
 * @param amount            monetary amount, never scaled by the consumer
 * @param currency          ISO 4217 currency code
 * @param type              whether the amount is available or ledger/accounting balance
 * @param updatedAt         instant reported by the provider for this balance
 */
public record Balance(
        String externalAccountId,
        String providerCode,
        BigDecimal amount,
        String currency,
        BalanceType type,
        Instant updatedAt) {
}
