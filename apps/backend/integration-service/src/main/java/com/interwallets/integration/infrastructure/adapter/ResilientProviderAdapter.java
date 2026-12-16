package com.interwallets.integration.infrastructure.adapter;

import com.interwallets.common.model.Account;
import com.interwallets.common.model.Balance;
import com.interwallets.common.model.Movement;
import com.interwallets.integration.domain.port.ProviderAdapter;
import com.interwallets.integration.domain.port.ProviderCapabilityDescriptor;
import com.interwallets.integration.domain.port.ProviderOperationResult;
import com.interwallets.integration.domain.port.ProviderUnavailableException;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.retry.Retry;
import com.interwallets.integration.domain.port.OperationOutcome;
import com.interwallets.integration.domain.port.ProviderOperation;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.function.Supplier;

/**
 * Wraps the reads of an adapter with the Resilience4j instances of its provider: retry outside, circuit breaker
 * inside (the order of the Resilience4j aspects). Writes pass through untouched: they are never retried, the
 * idempotency of a transfer belongs to transfer-service.
 */
public class ResilientProviderAdapter implements ProviderAdapter {

    private final ProviderAdapter delegate;
    private final Retry retry;
    private final CircuitBreaker circuitBreaker;

    public ResilientProviderAdapter(ProviderAdapter delegate, Retry retry, CircuitBreaker circuitBreaker) {
        this.delegate = delegate;
        this.retry = retry;
        this.circuitBreaker = circuitBreaker;
    }

    private <T> T read(Supplier<T> call) {
        Supplier<T> guarded = CircuitBreaker.decorateSupplier(circuitBreaker, call);
        try {
            return Retry.decorateSupplier(retry, guarded).get();
        } catch (CallNotPermittedException ex) {
            throw new ProviderUnavailableException(
                    delegate.providerCode(), "circuit_open", "Circuit open for " + delegate.providerCode(), ex);
        }
    }

    @Override
    public String providerCode() {
        return delegate.providerCode();
    }

    @Override
    public List<Account> accounts(String externalUserId) {
        return read(() -> delegate.accounts(externalUserId));
    }

    @Override
    public List<Balance> balances(String externalAccountId) {
        return read(() -> delegate.balances(externalAccountId));
    }

    @Override
    public List<Movement> movements(String externalAccountId, Instant from, Instant to) {
        return read(() -> delegate.movements(externalAccountId, from, to));
    }

    @Override
    public ProviderOperationResult debit(
            String externalAccountId, BigDecimal amount, String currency, String reference) {
        return delegate.debit(externalAccountId, amount, currency, reference);
    }

    @Override
    public ProviderOperationResult credit(
            String externalAccountId, BigDecimal amount, String currency, String reference) {
        return delegate.credit(externalAccountId, amount, currency, reference);
    }

    @Override
    public OperationOutcome execute(ProviderOperation operation) {
        return delegate.execute(operation);
    }

    @Override
    public OperationOutcome lookup(ProviderOperation operation) {
        return read(() -> delegate.lookup(operation));
    }

    @Override
    public List<ProviderCapabilityDescriptor> capabilities() {
        return delegate.capabilities();
    }
}
