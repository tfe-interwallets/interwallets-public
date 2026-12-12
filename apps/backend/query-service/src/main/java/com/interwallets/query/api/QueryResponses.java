package com.interwallets.query.api;

import java.util.List;

/**
 * Response contracts of query-service consumed by the web BFF (Integración 3, contract v2).
 *
 * <p>Amounts are integer cents of currencies with two decimals (ARS, USD, EUR). Instants are ISO-8601. Account ids
 * are the ids of the linked accounts in consent-service, never the provider's account number (RNF-41).</p>
 *
 * <p>Rules (RF-09, RF-10, RF-11, RF-18, RNF-11): every amount keeps its provider, currency, balance type and update
 * instant; an unknown amount is {@code null}, never zero; totals only add amounts of the same currency and balance
 * type, and say whether they are complete.</p>
 *
 * <p>[MOCK-INTEGRACION-1] The former shapes (wallet name → cents, fixed Sauce/Junco/Ceibo catalog, ARS only) are kept
 * in {@code infrastructure.mock.Integration1QueryFixtures}, not deleted.</p>
 */
public final class QueryResponses {

    /** Provider status in a query: it answered, or it did not (timeout, 5xx, circuit open, malformed answer). */
    public static final String PROVIDER_OK = "ok";
    public static final String PROVIDER_UNAVAILABLE = "unavailable";

    private QueryResponses() {
    }

    /** A linked account with an active READ consent. */
    public record AccountRef(
            String accountId,
            String providerId,
            String providerName,
            String maskedRef,
            String currency) {
    }

    /**
     * Balance of one account. {@code balanceType}, {@code cents} and {@code updatedAt} are {@code null} when the
     * provider did not answer.
     *
     * @param balanceType {@code AVAILABLE} or {@code LEDGER}
     * @param stale       the provider's update instant is older than {@code app.query.stale-after} (RF-16)
     */
    public record AccountBalance(
            String accountId,
            String maskedRef,
            String currency,
            String balanceType,
            Long cents,
            String updatedAt,
            boolean stale) {
    }

    /** Balances of one provider; {@code status} is {@link #PROVIDER_OK} or {@link #PROVIDER_UNAVAILABLE}. */
    public record ProviderBalances(
            String providerId,
            String name,
            String status,
            List<AccountBalance> accounts) {
    }

    /** Sum of the known amounts of one currency and balance type; {@code complete=false} when one is missing. */
    public record BalanceTotal(String currency, String balanceType, long cents, boolean complete) {
    }

    public record BalanceSnapshot(
            String consultedAt,
            List<ProviderBalances> providers,
            List<BalanceTotal> totals) {
    }

    /**
     * One movement. {@code cents} is negative for debits.
     *
     * @param id   {@code <providerId>:<provider movement id>}
     * @param kind {@code credit} or {@code debit}
     */
    public record Movement(
            String id,
            String accountId,
            String title,
            String kind,
            String status,
            String occurredAt,
            long cents,
            String currency) {
    }

    public record MovementHistory(
            String consultedAt,
            List<AccountRef> accounts,
            List<Movement> movements,
            List<String> unavailableProviders) {
    }
}
