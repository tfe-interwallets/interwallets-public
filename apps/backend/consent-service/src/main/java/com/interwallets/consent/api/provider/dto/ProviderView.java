package com.interwallets.consent.api.provider.dto;

import com.interwallets.consent.application.model.ProviderState;
import java.time.Instant;
import java.util.List;
import java.util.Locale;

/**
 * One provider with its status for the user. Links and consents only: balances belong to query-service.
 *
 * @param id        provider code ({@code sim-a}, {@code sim-b}, {@code sim-c})
 * @param status    {@code not_linked}, {@code linked}, {@code expired} or {@code revoked}
 * @param scope     {@code READ} or {@code TRANSFER}; {@code null} when never linked
 * @param expiresAt expiry of the current consent; {@code null} when never linked or revoked
 */
// TODO API (P5): status and scope as enums with @JsonValue instead of String, so OpenAPI lists their values.
public record ProviderView(
        String id,
        String name,
        String status,
        String scope,
        Instant expiresAt,
        List<AccountView> accounts) {

    public static ProviderView of(ProviderState state) {
        return new ProviderView(
                state.provider().code(),
                state.provider().name(),
                state.status().name().toLowerCase(Locale.ROOT),
                state.scope() == null ? null : state.scope().name(),
                state.expiresAt(),
                state.accounts().stream().map(AccountView::of).toList());
    }
}
