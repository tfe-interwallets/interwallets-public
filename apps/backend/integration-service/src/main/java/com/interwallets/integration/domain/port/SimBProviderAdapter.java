package com.interwallets.integration.domain.port;

import com.interwallets.common.model.Account;
import com.interwallets.common.model.Balance;
import com.interwallets.common.model.Movement;
import com.interwallets.common.model.ProviderError;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Set;

/**
 * Provider B stub.
 *
 * <p>TODO: call {@code sim-b} (cursor pagination, ledger balance, epoch millis, {@code acct}
 * field names) and map its payloads to common-model records.</p>
 */
public class SimBProviderAdapter implements ProviderAdapter {

    public static final String PROVIDER_CODE = "sim-b";

    @Override
    public String providerCode() {
        return PROVIDER_CODE;
    }

    @Override
    public List<Account> accounts(String externalUserId) {
        // TODO: GET /v1/wallets?cursor=&limit= and map to Account.
        return List.of();
    }

    @Override
    public List<Balance> balances(String externalAccountId) {
        // TODO: GET /v1/wallets/{acct}/balance and map ledger balance to Balance(LEDGER).
        return List.of();
    }

    @Override
    public List<Movement> movements(String externalAccountId, Instant from, Instant to) {
        // TODO: GET /v1/wallets/{acct}/movements and map to Movement.
        return List.of();
    }

    @Override
    public ProviderOperationResult debit(
            String externalAccountId, BigDecimal amount, String currency, String reference) {
        // TODO: POST /v1/wallets/{acct}/debit.
        return new ProviderOperationResult(null, false, new ProviderError(
                PROVIDER_CODE, "NOT_IMPLEMENTED", "sim-b debit adapter is a skeleton", false, Instant.now()));
    }

    @Override
    public ProviderOperationResult credit(
            String externalAccountId, BigDecimal amount, String currency, String reference) {
        // TODO: POST /v1/wallets/{acct}/credit.
        return new ProviderOperationResult(null, false, new ProviderError(
                PROVIDER_CODE, "NOT_IMPLEMENTED", "sim-b credit adapter is a skeleton", false, Instant.now()));
    }

    @Override
    public List<ProviderCapabilityDescriptor> capabilities() {
        return List.of(
                new ProviderCapabilityDescriptor("accounts", "read", true, com.interwallets.integration.domain.AuthMode.API_KEY),
                new ProviderCapabilityDescriptor("balances", "read", true, com.interwallets.integration.domain.AuthMode.API_KEY),
                new ProviderCapabilityDescriptor("movements", "read", true, com.interwallets.integration.domain.AuthMode.API_KEY),
                new ProviderCapabilityDescriptor("transfers", "debit", true, com.interwallets.integration.domain.AuthMode.API_KEY),
                new ProviderCapabilityDescriptor("transfers", "credit", true, com.interwallets.integration.domain.AuthMode.API_KEY));
    }

    public Set<String> supportedOperations() {
        return Set.of("accounts:read", "balances:read", "movements:read", "transfers:debit", "transfers:credit");
    }
}
