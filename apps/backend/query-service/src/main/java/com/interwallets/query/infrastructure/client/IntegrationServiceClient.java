package com.interwallets.query.infrastructure.client;

import com.interwallets.common.model.Balance;
import com.interwallets.common.model.Movement;
import com.interwallets.query.application.CallContext;
import com.interwallets.query.application.ProviderReadException;
import com.interwallets.query.application.ProviderReads;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

/**
 * integration-service ({@code /internal/integration/providers/{code}/accounts/{id}/...}) through the load-balanced
 * {@code RestClient}.
 *
 * <p>HTTP downstream failures (404, 408, 429, 5xx) and transport/timeout failures become {@link ProviderReadException}
 * without exposing the external account id (RNF-41), so {@code RemoteQueryReader} marks the provider unavailable.
 * Authorization rejections (401, 403) and deserialisation errors propagate instead of hiding behind availability.</p>
 */
public class IntegrationServiceClient implements ProviderReads {

    private static final String ACCOUNT = "/internal/integration/providers/{code}/accounts/{accountId}";
    private static final ParameterizedTypeReference<List<Balance>> BALANCES = new ParameterizedTypeReference<>() {
    };
    private static final ParameterizedTypeReference<List<Movement>> MOVEMENTS = new ParameterizedTypeReference<>() {
    };

    private final RestClient rest;

    public IntegrationServiceClient(RestClient rest) {
        this.rest = rest;
    }

    @Override
    public List<Balance> balances(CallContext context, String providerCode, String externalAccountId) {
        try {
            return readBalances(context, providerCode, externalAccountId);
        } catch (ProviderReadException ex) {
            if (ex.getCause() instanceof HttpServerErrorException failure) {
                if (hasProblem(failure, 503, "circuit_open")) {
                    throw new ProviderReadException.CircuitOpen(ex);
                }
                if (hasProblem(failure, 502, "incomplete_response")) {
                    return List.of();
                }
            }
            throw ex;
        }
    }

    private static boolean hasProblem(HttpServerErrorException failure, int status, String code) {
        if (failure.getStatusCode().value() != status) {
            return false;
        }
        try {
            ProblemDetail problem = failure.getResponseBodyAs(ProblemDetail.class);
            return problem != null && java.net.URI.create("urn:interwallets:integration:" + code).equals(problem.getType());
        } catch (RestClientException | IllegalStateException invalidBody) {
            return false;
        }
    }

    private List<Balance> readBalances(CallContext context, String providerCode, String externalAccountId) {
        List<Balance> balances = execute(providerCode, () -> rest.get()
                .uri(ACCOUNT + "/balances", providerCode, externalAccountId)
                .headers(headers -> DownstreamHeaders.relay(headers, context))
                .retrieve()
                .body(BALANCES));
        return balances == null ? List.of() : balances;
    }

    @Override
    public List<Movement> movements(
            CallContext context, String providerCode, String externalAccountId, Instant from, Instant to) {
        List<Movement> movements = execute(providerCode, () -> rest.get()
                .uri(builder -> builder
                        .path(ACCOUNT + "/movements")
                        .queryParamIfPresent("from", Optional.ofNullable(from))
                        .queryParamIfPresent("to", Optional.ofNullable(to))
                        .build(providerCode, externalAccountId))
                .headers(headers -> DownstreamHeaders.relay(headers, context))
                .retrieve()
                .body(MOVEMENTS));
        return movements == null ? List.of() : movements;
    }

    private static <T> T execute(String providerCode, Supplier<T> call) {
        try {
            return call.get();
        } catch (HttpClientErrorException ex) {
            HttpStatusCode status = ex.getStatusCode();
            if (status.value() == HttpStatus.UNAUTHORIZED.value() || status.value() == HttpStatus.FORBIDDEN.value()) {
                throw new ResponseStatusException(status, "integration-service rejected authorization", ex);
            }
            if (status.value() == HttpStatus.NOT_FOUND.value()
                    || status.value() == HttpStatus.REQUEST_TIMEOUT.value()
                    || status.value() == HttpStatus.TOO_MANY_REQUESTS.value()) {
                throw new ProviderReadException(
                        "integration-service returned " + status.value() + " for " + providerCode, ex);
            }
            throw new ProviderReadException(
                    "integration-service returned unexpected status " + status.value() + " for " + providerCode, ex);
        } catch (HttpServerErrorException ex) {
            throw new ProviderReadException(
                    "integration-service returned " + ex.getStatusCode().value() + " for " + providerCode, ex);
        } catch (ResourceAccessException ex) {
            throw new ProviderReadException("integration-service unreachable for " + providerCode, ex);
        }
    }
}
