package com.interwallets.query.api;

import com.interwallets.common.model.Account;
import com.interwallets.query.api.QueryResponses.AccountBalance;
import com.interwallets.query.api.QueryResponses.BalanceSnapshot;
import com.interwallets.query.api.QueryResponses.Movement;
import com.interwallets.query.api.QueryResponses.MovementHistory;
import com.interwallets.query.infrastructure.client.ConsentServiceClient;
import com.interwallets.query.infrastructure.mock.MockQueryFixtures;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/**
 * Read endpoints consumed by the web BFF ({@code /api/bff/*}).
 *
 * <p>⚠️ MOCK — INTEGRACIÓN 1: {@code balances}, {@code movements} and the per-account routes answer
 * fixed, in-memory, non-persistent data from {@link MockQueryFixtures}. Happy path only.</p>
 *
 * <p>[ESCENARIO-DESACTIVADO] Not implemented here (they were simulated by the front MSW mock):
 * {@code ?query=initial|refresh} (partial first balance), {@code ?scenario=partial|error|empty} and
 * {@code ?retry=1} (unavailable wallets on movements). Unknown query parameters are ignored.</p>
 */
@RestController
public class QueryController {

    private final ConsentServiceClient consentServiceClient;
    private final MockQueryFixtures mock;

    public QueryController(ConsentServiceClient consentServiceClient, MockQueryFixtures mock) {
        this.consentServiceClient = consentServiceClient;
        this.mock = mock;
    }

    @GetMapping("/health-secured")
    @PreAuthorize("hasAnyRole('wallet-user', 'wallet-viewer', 'platform-admin')")
    public Map<String, Object> healthSecured(@AuthenticationPrincipal Jwt jwt) {
        return Map.of(
                "status", "ok",
                "service", "query-service",
                "userId", jwt.getSubject());
    }

    /**
     * Skeleton read model. The user id always comes from the token, never from the request.
     */
    @GetMapping("/api/queries/accounts")
    @PreAuthorize("hasAuthority('SCOPE_accounts:read')")
    public List<Account> accounts(@AuthenticationPrincipal Jwt jwt) {
        return consentServiceClient.linkedAccounts(UUID.fromString(jwt.getSubject()));
    }

    /** ⚠️ MOCK — aggregated balance per wallet (front {@code BalanceSnapshot}). */
    @GetMapping("/api/queries/balances")
    @PreAuthorize("hasAuthority('SCOPE_accounts:read')")
    public BalanceSnapshot balances() {
        return mock.balances();
    }

    /** ⚠️ MOCK — unified movement history (front {@code MovementHistory}). */
    @GetMapping("/api/queries/movements")
    @PreAuthorize("hasAuthority('SCOPE_accounts:read')")
    public MovementHistory movements() {
        return mock.movements();
    }

    /** ⚠️ MOCK — balance of one account. Not consumed by the UI yet. 404 for unknown accounts. */
    @GetMapping("/api/queries/accounts/{accountId}/balance")
    @PreAuthorize("hasAuthority('SCOPE_accounts:read')")
    public AccountBalance accountBalance(@PathVariable String accountId) {
        return mock.accountBalance(accountId).orElseThrow(QueryController::accountNotFound);
    }

    /** ⚠️ MOCK — movements of one account. Not consumed by the UI yet. 404 for unknown accounts. */
    @GetMapping("/api/queries/accounts/{accountId}/movements")
    @PreAuthorize("hasAuthority('SCOPE_accounts:read')")
    public List<Movement> accountMovements(@PathVariable String accountId) {
        return mock.accountMovements(accountId).orElseThrow(QueryController::accountNotFound);
    }

    private static ResponseStatusException accountNotFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "account_not_found");
    }
}
