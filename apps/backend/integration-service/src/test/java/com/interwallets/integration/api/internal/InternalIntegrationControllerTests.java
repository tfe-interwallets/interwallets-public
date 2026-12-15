package com.interwallets.integration.api.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.interwallets.common.model.Balance;
import com.interwallets.common.model.BalanceType;
import com.interwallets.common.model.Movement;
import com.interwallets.common.model.MovementDirection;
import com.interwallets.integration.api.internal.InternalIntegrationController.UnknownProviderException;
import com.interwallets.integration.domain.port.MalformedProviderResponse;
import com.interwallets.integration.domain.port.ProviderAdapter;
import com.interwallets.integration.domain.port.ProviderCredentialsException;
import com.interwallets.integration.domain.port.ProviderReadException;
import com.interwallets.integration.domain.port.ProviderUnavailableException;
import com.interwallets.integration.domain.port.UnknownProviderAccountException;
import com.interwallets.integration.infrastructure.adapter.ProviderAdapterRegistry;
import java.math.BigDecimal;
import java.net.URI;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;

/** The internal read API without a server: delegation to the adapter and the RFC 9457 error mapping (RNF-40/41). */
class InternalIntegrationControllerTests {

    private static final Instant NOW = Instant.parse("2026-12-15T10:00:00Z");
    private static final String ACCOUNT = "A-0001";

    private final ProviderAdapter simA = mock(ProviderAdapter.class);
    private InternalIntegrationController controller;

    @BeforeEach
    void setUp() {
        when(simA.providerCode()).thenReturn("sim-a");
        controller = new InternalIntegrationController(
                new ProviderAdapterRegistry(List.of(simA)), Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void readsTheBalancesFromTheProviderAdapter() {
        Balance balance = new Balance(ACCOUNT, "sim-a", new BigDecimal("10.00"), "ARS", BalanceType.AVAILABLE, NOW);
        when(simA.balances(ACCOUNT)).thenReturn(List.of(balance));

        assertThat(controller.balances("sim-a", ACCOUNT)).containsExactly(balance);
    }

    @Test
    void readsTheMovementsOfARange() {
        Instant from = NOW.minusSeconds(3600);
        Movement movement = new Movement(
                "M-1", ACCOUNT, new BigDecimal("1.00"), "ARS", MovementDirection.DEBIT, NOW, "coffee");
        when(simA.movements(ACCOUNT, from, NOW)).thenReturn(List.of(movement));

        assertThat(controller.movements("sim-a", ACCOUNT, from, NOW)).containsExactly(movement);
    }

    @Test
    void anUnknownProviderIsA404WithoutRetry() {
        assertThatThrownBy(() -> controller.balances("sim-x", ACCOUNT))
                .isInstanceOf(UnknownProviderException.class);

        ProblemDetail problem = controller.unknownProvider(new UnknownProviderException("sim-x"));

        assertThat(problem.getStatus()).isEqualTo(404);
        assertThat(problem.getProperties())
                .containsEntry("code", "provider_not_found")
                .containsEntry("provider", "sim-x")
                .containsEntry("retryable", false)
                .containsEntry("occurredAt", NOW);
        assertThat(problem.getType()).isEqualTo(URI.create("urn:interwallets:integration:provider_not_found"));
    }

    @Test
    void anUnknownAccountIsA404() {
        ProblemDetail problem = controller.providerFailure(new UnknownProviderAccountException("sim-a"));

        assertThat(problem.getStatus()).isEqualTo(HttpStatus.NOT_FOUND.value());
        assertThat(problem.getProperties()).containsEntry("retryable", false);
    }

    @Test
    void anUnavailableProviderIsARetryable503() {
        ProblemDetail problem = controller.providerFailure(new ProviderUnavailableException(
                "sim-a", "provider_unavailable", "sim-a did not answer", null));

        assertThat(problem.getStatus()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE.value());
        assertThat(problem.getTitle()).isEqualTo("provider_unavailable");
        assertThat(problem.getProperties())
                .containsEntry("code", "provider_unavailable")
                .containsEntry("retryable", true);
    }

    @Test
    void aMalformedPayloadOrRejectedCredentialIsA502WithoutRetry() {
        for (ProviderReadException failure : List.of(
                new MalformedProviderResponse("sim-a", "missing currency"),
                new ProviderCredentialsException("sim-a"))) {
            ProblemDetail problem = controller.providerFailure(failure);

            assertThat(problem.getStatus()).isEqualTo(HttpStatus.BAD_GATEWAY.value());
            assertThat(problem.getProperties()).containsEntry("retryable", false);
        }
    }

    @Test
    void theErrorNeverCarriesTheExternalAccountId() {
        // RNF-41: Spring would fill a null instance with the request path, which includes the account id.
        ProblemDetail problem = controller.providerFailure(new ProviderUnavailableException(
                "sim-a", "provider_unavailable", "sim-a did not answer", null));

        assertThat(problem.getInstance()).isEqualTo(URI.create("/internal/integration/providers/sim-a"));
        assertThat(problem.toString()).doesNotContain(ACCOUNT);
    }
}
