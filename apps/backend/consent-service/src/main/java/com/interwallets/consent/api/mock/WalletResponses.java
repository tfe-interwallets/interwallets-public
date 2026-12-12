package com.interwallets.consent.api.mock;

import java.util.List;
import java.util.Map;

/**
 * Response contracts of the wallet (provider link) endpoints, matching the shapes the web front consumes
 * ({@code apps/web/lib/wallets/demo-wallets.ts}).
 */
public final class WalletResponses {

    private WalletResponses() {
    }

    /** Front type {@code WalletConnection}: provider id, link status and linked account ids. */
    public record WalletConnection(String id, String status, List<String> accounts) {
    }

    /**
     * Front type {@code WalletSnapshot}.
     *
     * <p>Minimal extension over the former front mock: {@code syncedAt} ({@code HH:mm}) replaces the hardcoded
     * {@code demoSyncTime}, and {@code balances} (cents per account) replaces {@code walletBalances}.</p>
     */
    public record WalletSnapshot(
            List<WalletConnection> connections,
            List<String> unavailable,
            String syncedAt,
            Map<String, Long> balances) {
    }
}
