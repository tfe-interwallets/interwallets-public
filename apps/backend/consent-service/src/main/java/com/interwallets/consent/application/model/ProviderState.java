package com.interwallets.consent.application.model;

import com.interwallets.consent.domain.account.LinkedAccount;
import com.interwallets.consent.domain.consent.ConsentScope;
import java.time.Instant;
import java.util.List;

/**
 * Status of one provider for one user.
 *
 * @param scope     scope of the current (or last) consent; {@code null} when never linked
 * @param expiresAt expiry of the current consent; {@code null} when never linked or revoked
 * @param accounts  accounts associated with the link; empty when never linked
 */
public record ProviderState(
        ProviderInfo provider,
        LinkState status,
        ConsentScope scope,
        Instant expiresAt,
        List<LinkedAccount> accounts) {

    public static ProviderState notLinked(ProviderInfo provider) {
        return new ProviderState(provider, LinkState.NOT_LINKED, null, null, List.of());
    }
}
