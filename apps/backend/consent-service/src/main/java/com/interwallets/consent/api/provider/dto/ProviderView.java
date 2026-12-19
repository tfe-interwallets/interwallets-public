package com.interwallets.consent.api.provider.dto;

import com.interwallets.consent.application.model.LinkState;
import com.interwallets.consent.application.model.ProviderState;
import com.interwallets.consent.domain.consent.ConsentScope;
import java.time.Instant;
import java.util.List;

/**
 * One provider with its status for the user. Links and consents only: balances belong to query-service.
 *
 * @param id        provider code ({@code sim-a}, {@code sim-b}, {@code sim-c})
 * @param status    {@code not_linked}, {@code linked}, {@code expired} or {@code revoked}
 * @param scope     {@code READ} or {@code TRANSFER}; {@code null} when never linked
 * @param expiresAt expiry of the current consent; {@code null} when never linked or revoked
 */
public record ProviderView(
        String id,
        String name,
        boolean supportsTransfers,
        LinkState status,
        ConsentScope scope,
        Instant expiresAt,
        List<AccountView> accounts) {

    public static ProviderView of(ProviderState state) {
        return new ProviderView(
                state.provider().code(),
                state.provider().name(),
                state.provider().supportsTransfers(),
                state.status(),
                state.scope(),
                state.expiresAt(),
                state.accounts().stream().map(AccountView::of).toList());
    }
}
