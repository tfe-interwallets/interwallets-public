package com.interwallets.query.api;

import com.interwallets.query.api.QueryResponses.AccountBalance;
import com.interwallets.query.api.QueryResponses.AccountRef;
import com.interwallets.query.api.QueryResponses.BalanceSnapshot;
import com.interwallets.query.api.QueryResponses.Movement;
import com.interwallets.query.api.QueryResponses.MovementHistory;
import com.interwallets.query.application.CallContext;
import com.interwallets.query.application.QueryReader;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/**
 * Read endpoints consumed by the web BFF ({@code /api/bff/*}), contract v2 ({@link QueryResponses}).
 *
 * <p>The data comes from {@link QueryReader}: the real composition of consent-service and integration-service, or the
 * in-memory mock when {@code app.query.mock-enabled=true}. The user is always the token's {@code sub}; the token is
 * relayed to the services behind.</p>
 */
@RestController
public class QueryController {

    /** Set by the api-gateway ({@code CorrelationIdFilter}); relayed to consent-service and integration-service. */
    static final String CORRELATION_ID = "X-Correlation-Id";

    private final QueryReader reader;

    public QueryController(QueryReader reader) {
        this.reader = reader;
    }

    @GetMapping("/health-secured")
    @PreAuthorize("hasAnyRole('wallet-user', 'wallet-viewer', 'platform-admin')")
    public Map<String, Object> healthSecured(@AuthenticationPrincipal Jwt jwt) {
        return Map.of(
                "status", "ok",
                "service", "query-service",
                "userId", jwt.getSubject());
    }

    /** Linked accounts with an active READ consent. */
    @GetMapping("/api/queries/accounts")
    @PreAuthorize("hasAuthority('SCOPE_accounts:read')")
    public List<AccountRef> accounts(
            @AuthenticationPrincipal Jwt jwt,
            @RequestHeader(name = CORRELATION_ID, required = false) String correlationId) {
        // Before Integración 3 this did UUID.fromString(jwt.getSubject()): the sub is an opaque string, not a UUID.
        return reader.accounts(context(jwt, correlationId));
    }

    /** Balance per account and totals per currency and balance type (RF-09, RF-10, RF-18). */
    @GetMapping("/api/queries/balances")
    @PreAuthorize("hasAuthority('SCOPE_accounts:read')")
    public BalanceSnapshot balances(
            @AuthenticationPrincipal Jwt jwt,
            @RequestHeader(name = CORRELATION_ID, required = false) String correlationId) {
        return reader.balances(context(jwt, correlationId));
    }

    /** Movements of every linked account in one view (RF-11, RF-12). */
    @GetMapping("/api/queries/movements")
    @PreAuthorize("hasAuthority('SCOPE_accounts:read')")
    public MovementHistory movements(
            @AuthenticationPrincipal Jwt jwt,
            @RequestHeader(name = CORRELATION_ID, required = false) String correlationId) {
        return reader.movements(context(jwt, correlationId));
    }

    /** Balance of one linked account. Not consumed by the UI yet. 404 when it is not one of the user's accounts. */
    @GetMapping("/api/queries/accounts/{accountId}/balance")
    @PreAuthorize("hasAuthority('SCOPE_accounts:read')")
    public AccountBalance accountBalance(
            @AuthenticationPrincipal Jwt jwt,
            @RequestHeader(name = CORRELATION_ID, required = false) String correlationId,
            @PathVariable String accountId) {
        return reader.balances(context(jwt, correlationId)).providers().stream()
                .flatMap(provider -> provider.accounts().stream())
                .filter(account -> account.accountId().equals(accountId))
                .findFirst()
                .orElseThrow(QueryController::accountNotFound);
    }

    /** Movements of one linked account. Not consumed by the UI yet. 404 when it is not one of the user's accounts. */
    @GetMapping("/api/queries/accounts/{accountId}/movements")
    @PreAuthorize("hasAuthority('SCOPE_accounts:read')")
    public List<Movement> accountMovements(
            @AuthenticationPrincipal Jwt jwt,
            @RequestHeader(name = CORRELATION_ID, required = false) String correlationId,
            @PathVariable String accountId) {
        MovementHistory history = reader.movements(context(jwt, correlationId));
        if (history.accounts().stream().noneMatch(account -> account.accountId().equals(accountId))) {
            throw accountNotFound();
        }
        return history.movements().stream().filter(movement -> movement.accountId().equals(accountId)).toList();
    }

    private static ResponseStatusException accountNotFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "account_not_found");
    }

    private static CallContext context(Jwt jwt, String correlationId) {
        return new CallContext(jwt.getTokenValue(), correlationId);
    }
}
