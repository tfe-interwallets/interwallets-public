package com.interwallets.integration.infrastructure.adapter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.interwallets.common.model.Balance;
import com.interwallets.common.model.BalanceType;
import com.interwallets.integration.domain.port.ProviderAdapter;
import com.interwallets.integration.domain.port.ProviderOperation;
import com.interwallets.integration.domain.port.ProviderUnavailableException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.retry.RetryConfig;
import io.github.resilience4j.retry.RetryRegistry;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ResilientProviderAdapterTests {

    private static final Instant NOW = Instant.parse("2026-12-15T10:00:00Z");
    private static final Balance BALANCE = new Balance("A-0001", "sim-a", new BigDecimal("10.00"), "ARS",
            BalanceType.AVAILABLE, NOW);

    private ProviderAdapter delegate;

    @BeforeEach
    void setUp() {
        delegate = mock(ProviderAdapter.class);
        when(delegate.providerCode()).thenReturn("sim-a");
    }

    @Test
    void retriesReadsAndSucceedsWithinMaxAttempts() {
        ResilientProviderAdapter adapter = retryingAdapter();

        when(delegate.balances("A-0001"))
                .thenThrow(new ProviderUnavailableException("sim-a", "provider_unavailable", "boom", null))
                .thenThrow(new ProviderUnavailableException("sim-a", "provider_unavailable", "boom", null))
                .thenReturn(List.of(BALANCE));

        assertThat(adapter.balances("A-0001")).containsExactly(BALANCE);
        verify(delegate, times(3)).balances("A-0001");
    }

    @Test
    void doesNotRetryBeyondMaxAttempts() {
        ResilientProviderAdapter adapter = retryingAdapter();

        when(delegate.balances("A-0001"))
                .thenThrow(new ProviderUnavailableException("sim-a", "provider_unavailable", "boom", null));

        assertThatThrownBy(() -> adapter.balances("A-0001")).isInstanceOf(ProviderUnavailableException.class);
        verify(delegate, times(3)).balances("A-0001");
    }

    @Test
    void neverRetriesExecuteWrites() {
        ResilientProviderAdapter adapter = retryingAdapter();
        ProviderOperation op = new ProviderOperation("A-0001", "holder-1", UUID.randomUUID(), "DEBIT", 100, "ARS", null, UUID.randomUUID());

        when(delegate.execute(op))
                .thenThrow(new ProviderUnavailableException("sim-a", "provider_unavailable", "boom", null));

        assertThatThrownBy(() -> adapter.execute(op)).isInstanceOf(ProviderUnavailableException.class);
        verify(delegate, times(1)).execute(op);
    }

    @Test
    void circuitBreakerOpensRejectsWithoutCallingProviderAndHalfOpens() {
        RetryRegistry retries = RetryRegistry.of(RetryConfig.custom().maxAttempts(1).build());
        CircuitBreakerRegistry cbs = CircuitBreakerRegistry.of(CircuitBreakerConfig.custom()
                .slidingWindowSize(4)
                .minimumNumberOfCalls(4)
                .failureRateThreshold(50)
                .waitDurationInOpenState(Duration.ofSeconds(30))
                .permittedNumberOfCallsInHalfOpenState(1)
                .automaticTransitionFromOpenToHalfOpenEnabled(false)
                .recordExceptions(ProviderUnavailableException.class)
                .build());
        CircuitBreaker cb = cbs.circuitBreaker("sim-a");
        ResilientProviderAdapter adapter = new ResilientProviderAdapter(delegate, retries.retry("sim-a"), cb);

        when(delegate.balances("A-0001"))
                .thenThrow(new ProviderUnavailableException("sim-a", "provider_unavailable", "boom", null));

        for (int i = 0; i < 4; i++) {
            assertThatThrownBy(() -> adapter.balances("A-0001")).isInstanceOf(ProviderUnavailableException.class);
        }
        assertThat(cb.getState()).isEqualTo(CircuitBreaker.State.OPEN);
        verify(delegate, times(4)).balances("A-0001");

        // while open: rejected by CB without calling the provider
        assertThatThrownBy(() -> adapter.balances("A-0001"))
                .isInstanceOf(ProviderUnavailableException.class)
                .hasMessageContaining("Circuit open")
                .extracting(error -> ((ProviderUnavailableException) error).code()).isEqualTo("circuit_open");
        verify(delegate, times(4)).balances("A-0001");

        // half-open probe succeeds and closes the circuit
        cb.transitionToHalfOpenState();
        assertThat(cb.getState()).isEqualTo(CircuitBreaker.State.HALF_OPEN);
        org.mockito.Mockito.reset(delegate);
        when(delegate.providerCode()).thenReturn("sim-a");
        when(delegate.balances("A-0001")).thenReturn(List.of(BALANCE));
        assertThat(adapter.balances("A-0001")).containsExactly(BALANCE);
        verify(delegate, times(1)).balances("A-0001");
        assertThat(cb.getState()).isIn(CircuitBreaker.State.HALF_OPEN, CircuitBreaker.State.CLOSED);
    }

    /** Adapter with 3 read attempts and a circuit breaker that never opens during the test. */
    private ResilientProviderAdapter retryingAdapter() {
        RetryRegistry retries = RetryRegistry.of(RetryConfig.custom()
                .maxAttempts(3)
                .waitDuration(Duration.ZERO)
                .retryOnException(ex -> ex instanceof ProviderUnavailableException)
                .build());
        CircuitBreakerRegistry cbs = CircuitBreakerRegistry.of(CircuitBreakerConfig.custom()
                .slidingWindowSize(10)
                .minimumNumberOfCalls(100)
                .failureRateThreshold(100)
                .build());
        return new ResilientProviderAdapter(delegate, retries.retry("sim-a"), cbs.circuitBreaker("sim-a"));
    }
}
