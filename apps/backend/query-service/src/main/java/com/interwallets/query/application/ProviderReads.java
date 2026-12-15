package com.interwallets.query.application;

import com.interwallets.common.model.Balance;
import com.interwallets.common.model.Movement;
import java.time.Instant;
import java.util.List;

/** Port to integration-service: reads of one provider account. Any exception marks the provider unavailable. */
public interface ProviderReads {

    List<Balance> balances(CallContext context, String providerCode, String externalAccountId);

    /** @param from lower bound (inclusive), or {@code null} to let the provider decide */
    List<Movement> movements(
            CallContext context, String providerCode, String externalAccountId, Instant from, Instant to);
}
