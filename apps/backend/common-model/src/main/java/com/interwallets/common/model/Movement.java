package com.interwallets.common.model;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Account movement reported by a provider.
 *
 * @param externalMovementId  provider-side movement identifier
 * @param externalAccountId   provider-side account identifier
 * @param amount              monetary amount
 * @param currency            ISO 4217 currency code
 * @param direction           debit or credit from the account holder's perspective
 * @param occurredAt          instant reported by the provider
 * @param description         optional provider description
 */
public record Movement(
        String externalMovementId,
        String externalAccountId,
        BigDecimal amount,
        String currency,
        MovementDirection direction,
        Instant occurredAt,
        String description) {
}
