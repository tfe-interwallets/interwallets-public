package com.interwallets.integration.infrastructure.adapter;

import com.interwallets.common.model.Account;
import com.interwallets.common.model.Balance;
import com.interwallets.common.model.Movement;
import com.interwallets.common.model.ProviderError;
import com.interwallets.integration.domain.port.ProviderAdapter;
import com.interwallets.integration.domain.port.ProviderCapabilityDescriptor;
import com.interwallets.integration.domain.port.ProviderOperationResult;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Set;

/**
 * Provider C stub.
 *
 * <p>TODO: call {@code sim-c} (local dates, minor units, Spanish field names) and map its
 * payloads to common-model records.</p>
 */
public class SimCProviderAdapter implements ProviderAdapter {

    public static final String PROVIDER_CODE = "sim-c";

    @Override
    public String providerCode() {
        return PROVIDER_CODE;
    }

    @Override
    public List<Account> accounts(String externalUserId) {
        // TODO: GET /api/cuentas and map to Account.
        return List.of();
    }

    @Override
    public List<Balance> balances(String externalAccountId) {
        // TODO: GET /api/cuentas/{id}/saldo and map to Balance.
        return List.of();
    }

    @Override
    public List<Movement> movements(String externalAccountId, Instant from, Instant to) {
        // TODO: GET /api/cuentas/{id}/movimientos and map to Movement.
        return List.of();
    }

    @Override
    public ProviderOperationResult debit(
            String externalAccountId, BigDecimal amount, String currency, String reference) {
        // TODO: POST /api/cuentas/{id}/debito.
        return new ProviderOperationResult(null, false, new ProviderError(
                PROVIDER_CODE, "NOT_IMPLEMENTED", "sim-c debit adapter is a skeleton", false, Instant.now()));
    }

    @Override
    public ProviderOperationResult credit(
            String externalAccountId, BigDecimal amount, String currency, String reference) {
        // TODO: POST /api/cuentas/{id}/credito.
        return new ProviderOperationResult(null, false, new ProviderError(
                PROVIDER_CODE, "NOT_IMPLEMENTED", "sim-c credit adapter is a skeleton", false, Instant.now()));
    }

    @Override
    public List<ProviderCapabilityDescriptor> capabilities() {
        return List.of(
                new ProviderCapabilityDescriptor("accounts", "read", true, com.interwallets.integration.domain.AuthMode.HMAC),
                new ProviderCapabilityDescriptor("balances", "read", true, com.interwallets.integration.domain.AuthMode.HMAC),
                new ProviderCapabilityDescriptor("movements", "read", true, com.interwallets.integration.domain.AuthMode.HMAC),
                new ProviderCapabilityDescriptor("transfers", "debit", true, com.interwallets.integration.domain.AuthMode.HMAC),
                new ProviderCapabilityDescriptor("transfers", "credit", true, com.interwallets.integration.domain.AuthMode.HMAC));
    }

    public Set<String> supportedOperations() {
        return Set.of("accounts:read", "balances:read", "movements:read", "transfers:debit", "transfers:credit");
    }
}
