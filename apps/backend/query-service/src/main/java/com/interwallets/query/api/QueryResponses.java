package com.interwallets.query.api;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.List;
import java.util.Map;

/**
 * Response contracts of query-service, matching exactly the shapes the web front consumes
 * ({@code apps/web/lib/balances/demo-balances.ts} and {@code apps/web/lib/movements/demo-movements.ts}).
 *
 * <p>Amounts are integer cents. Timestamps are ISO-8601 with offset; {@code time} fields are {@code HH:mm}.</p>
 */
public final class QueryResponses {

    private QueryResponses() {
    }

    /** Balance of one wallet; {@code null} in {@link BalanceSnapshot#wallets()} means "provider did not answer". */
    public record WalletBalance(long cents, String time) {
    }

    /** Front type {@code BalanceSnapshot}: wallet name (Sauce, Junco, Ceibo) to balance or {@code null}. */
    public record BalanceSnapshot(String time, Map<String, WalletBalance> wallets) {
    }

    /** Front type {@code Movement}. {@code destination} only exists for transfers. */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Movement(
            String id,
            String title,
            String kind,
            String account,
            String destination,
            String occurredAt,
            String status,
            long cents) {
    }

    /** Front type {@code MovementHistory}. */
    public record MovementHistory(
            String consultedAt,
            List<Movement> movements,
            List<Movement> scopedMovements,
            List<String> unavailableWallets) {
    }

    /** Balance of a single account (per-account route; not consumed by the UI yet). */
    public record AccountBalance(String accountId, long cents, String time) {
    }
}
