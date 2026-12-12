package com.interwallets.consent.api.mock;

import com.interwallets.consent.api.mock.WalletResponses.WalletSnapshot;
import com.interwallets.consent.infrastructure.mock.MockWalletStore;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/**
 * Wallet (provider) links of the authenticated user, consumed by the web BFF ({@code /api/bff/wallets}).
 *
 * <p>⚠️ MOCK — INTEGRACIÓN 1: every endpoint answers from {@link MockWalletStore}, an in-memory,
 * per-user, NON-PERSISTENT store. Happy path only. The user id always comes from the token.</p>
 *
 * <p>Authorization: reads need scope {@code accounts:read}. Keycloak has no consent scope yet, so link changes
 * need the realm role {@code wallet-user}.</p>
 *
 * <p>[ESCENARIO-DESACTIVADO] Not implemented here (they were simulated by the front MSW mock):
 * {@code ?scenario=empty|partial|error}, {@code ?refresh=1}, {@code ?fail=...}, {@code ?demo=...} and
 * {@code ?accounts=all}. Unknown query parameters are ignored.</p>
 *
 * <p>[MOCK-DESACTIVADO cuando app.consent.mock-enabled=false] The persistent API is
 * {@code ConsentProviderController} ({@code /api/consent/providers}). This mock stays active (default
 * {@code CONSENT_MOCK_ENABLED=true}) until the front moves to the new contract; it is switched off, not deleted.</p>
 */
@RestController
@ConditionalOnProperty(name = "app.consent.mock-enabled", havingValue = "true")
public class WalletController {

    private final MockWalletStore store;

    public WalletController(MockWalletStore store) {
        this.store = store;
    }

    /** Links, unavailable providers, sync time and balance per linked account (front {@code WalletSnapshot}). */
    @GetMapping("/api/consents/wallets")
    @PreAuthorize("hasAuthority('SCOPE_accounts:read')")
    public WalletSnapshot wallets(@AuthenticationPrincipal Jwt jwt) {
        return store.snapshot(jwt.getSubject());
    }

    /**
     * {@code operation} is {@code link}, {@code revoke} or {@code reactivate}. Answers the updated snapshot,
     * or 409 when the provider is unknown or the transition is not allowed (same rule as the former front mock).
     */
    @PostMapping("/api/consents/wallets/{provider}/{operation}")
    @PreAuthorize("hasRole('wallet-user')")
    public WalletSnapshot change(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable String provider,
            @PathVariable String operation) {
        return store.change(jwt.getSubject(), provider, operation)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT, "wallet_transition_not_allowed"));
    }
}
