package com.interwallets.integration.domain.port;

import com.interwallets.common.model.Account;
import com.interwallets.common.model.Balance;
import com.interwallets.common.model.Movement;
import com.interwallets.common.model.ProviderError;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * Anti-corruption port implemented once per provider.
 *
 * <p>Read methods return {@code common-model} records; write methods report a provider
 * reference or a normalised {@link ProviderError}. Retry must only ever wrap read methods.</p>
 */
public interface ProviderAdapter {

    String providerCode();

    List<Account> accounts(String externalUserId);

    List<Balance> balances(String externalAccountId);

    List<Movement> movements(String externalAccountId, Instant from, Instant to);

    ProviderOperationResult debit(
            String externalAccountId, BigDecimal amount, String currency, String reference);

    ProviderOperationResult credit(
            String externalAccountId, BigDecimal amount, String currency, String reference);

    default OperationOutcome execute(ProviderOperation operation) {
        return OperationOutcome.unsupported();
    }

    default OperationOutcome lookup(ProviderOperation operation) {
        return OperationOutcome.unknown();
    }

    List<ProviderCapabilityDescriptor> capabilities();
}
