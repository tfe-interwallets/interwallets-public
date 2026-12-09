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
 * Provider A stub.
 *
 * <p>TODO: call {@code sim-a} (offset pagination, available balance, ISO-8601 instants) and map
 * its payloads to common-model records. Resilience annotations/configuration must wrap reads
 * only.</p>
 */
public class SimAProviderAdapter implements ProviderAdapter {

    public static final String PROVIDER_CODE = "sim-a";

    @Override
    public String providerCode() {
        return PROVIDER_CODE;
    }

    @Override
    public List<Account> accounts(String externalUserId) {
        // TODO: GET /accounts?offset=&limit= and map to Account.
        return List.of();
    }

    @Override
    public List<Balance> balances(String externalAccountId) {
        // TODO: GET /accounts/{id}/balance and map available balance to Balance(AVAILABLE).
        return List.of();
    }

    @Override
    public List<Movement> movements(String externalAccountId, Instant from, Instant to) {
        // TODO: GET /accounts/{id}/movements and map to Movement.
        return List.of();
    }

    @Override
    public ProviderOperationResult debit(
            String externalAccountId, BigDecimal amount, String currency, String reference) {
        // TODO: POST /accounts/{id}/debit.
        return new ProviderOperationResult(null, false, new ProviderError(
                PROVIDER_CODE, "NOT_IMPLEMENTED", "sim-a debit adapter is a skeleton", false, Instant.now()));
    }

    @Override
    public ProviderOperationResult credit(
            String externalAccountId, BigDecimal amount, String currency, String reference) {
        // TODO: POST /accounts/{id}/credit.
        return new ProviderOperationResult(null, false, new ProviderError(
                PROVIDER_CODE, "NOT_IMPLEMENTED", "sim-a credit adapter is a skeleton", false, Instant.now()));
    }

    @Override
    public List<ProviderCapabilityDescriptor> capabilities() {
        return List.of(
                new ProviderCapabilityDescriptor("accounts", "read", true, com.interwallets.integration.domain.AuthMode.OAUTH2),
                new ProviderCapabilityDescriptor("balances", "read", true, com.interwallets.integration.domain.AuthMode.OAUTH2),
                new ProviderCapabilityDescriptor("movements", "read", true, com.interwallets.integration.domain.AuthMode.OAUTH2),
                new ProviderCapabilityDescriptor("transfers", "debit", true, com.interwallets.integration.domain.AuthMode.OAUTH2),
                new ProviderCapabilityDescriptor("transfers", "credit", true, com.interwallets.integration.domain.AuthMode.OAUTH2));
    }

    public Set<String> supportedOperations() {
        return Set.of("accounts:read", "balances:read", "movements:read", "transfers:debit", "transfers:credit");
    }
}
