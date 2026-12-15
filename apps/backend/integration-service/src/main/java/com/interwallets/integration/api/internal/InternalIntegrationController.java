package com.interwallets.integration.api.internal;

import com.interwallets.common.model.Balance;
import com.interwallets.common.model.Movement;
import com.interwallets.integration.domain.port.MalformedProviderResponse;
import com.interwallets.integration.domain.port.ProviderAdapter;
import com.interwallets.integration.domain.port.ProviderCredentialsException;
import com.interwallets.integration.domain.port.ProviderReadException;
import com.interwallets.integration.domain.port.ProviderUnavailableException;
import com.interwallets.integration.domain.port.UnknownProviderAccountException;
import com.interwallets.integration.infrastructure.adapter.ProviderAdapterRegistry;
import java.net.URI;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Reads of a provider account for query-service. Internal: the api-gateway denies {@code /internal/**}, and only
 * query-service calls it, with accounts that come from consent-service (object authorization lives there).
 *
 * <p>Errors are RFC 9457 {@link ProblemDetail} with a stable {@code code} property (BP-04): 404 unknown provider or
 * account, 503 provider unavailable (timeout, 408, 429, 5xx, circuit open) and 502 malformed payload or rejected
 * credentials (RNF-40).</p>
 */
@RestController
@RequestMapping("/internal/integration/providers/{providerCode}/accounts/{accountId}")
@PreAuthorize("hasAuthority('SCOPE_accounts:read')")
public class InternalIntegrationController {

    private static final Logger log = LoggerFactory.getLogger(InternalIntegrationController.class);

    private final ProviderAdapterRegistry adapters;
    private final Clock clock;

    public InternalIntegrationController(ProviderAdapterRegistry adapters, Clock clock) {
        this.adapters = adapters;
        this.clock = clock;
    }

    @GetMapping("/balances")
    public List<Balance> balances(@PathVariable String providerCode, @PathVariable String accountId) {
        return adapter(providerCode).balances(accountId);
    }

    @GetMapping("/movements")
    public List<Movement> movements(
            @PathVariable String providerCode,
            @PathVariable String accountId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to) {
        return adapter(providerCode).movements(accountId, from, to);
    }

    private ProviderAdapter adapter(String providerCode) {
        return adapters.find(providerCode).orElseThrow(() -> new UnknownProviderException(providerCode));
    }

    @ExceptionHandler(UnknownProviderException.class)
    ProblemDetail unknownProvider(UnknownProviderException ex) {
        return problem(HttpStatus.NOT_FOUND, ex.providerCode, "provider_not_found", ex.getMessage(), false);
    }

    @ExceptionHandler(ProviderReadException.class)
    ProblemDetail providerFailure(ProviderReadException ex) {
        HttpStatus status = switch (ex) {
            case UnknownProviderAccountException ignored -> HttpStatus.NOT_FOUND;
            case ProviderUnavailableException ignored -> HttpStatus.SERVICE_UNAVAILABLE;
            case MalformedProviderResponse ignored -> HttpStatus.BAD_GATEWAY;
            case ProviderCredentialsException ignored -> HttpStatus.BAD_GATEWAY;
        };
        if (status != HttpStatus.NOT_FOUND) {
            log.warn("Read from {} failed: {} ({})", ex.providerCode(), ex.code(), ex.getMessage());
        }
        boolean retryable = status == HttpStatus.SERVICE_UNAVAILABLE;
        // The message never carries provider payloads or secrets, only the failure kind.
        return problem(status, ex.providerCode(), ex.code(), ex.getMessage(), retryable);
    }

    /** RFC 9457 body with the same stable {@code code}/{@code retryable} properties the callers already parse. */
    private ProblemDetail problem(
            HttpStatus status, String providerCode, String code, String detail, boolean retryable) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setType(URI.create("urn:interwallets:integration:" + code));
        problem.setTitle(code);
        // Set explicitly: left null, Spring fills it with the request path, which carries the provider's
        // external account id (RNF-41).
        problem.setInstance(URI.create("/internal/integration/providers/" + providerCode));
        problem.setProperty("code", code);
        problem.setProperty("provider", providerCode);
        problem.setProperty("retryable", retryable);
        problem.setProperty("occurredAt", clock.instant());
        return problem;
    }

    static final class UnknownProviderException extends RuntimeException {

        private final String providerCode;

        UnknownProviderException(String providerCode) {
            super("Unknown provider: " + providerCode);
            this.providerCode = providerCode;
        }
    }
}
