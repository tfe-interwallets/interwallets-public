package com.interwallets.query.api;

import com.fasterxml.jackson.annotation.JsonValue;
import com.interwallets.common.model.BalanceType;
import java.time.Instant;
import java.util.List;
import java.util.Locale;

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
 * <p>The JSON keeps the strings of contract v2: the enums below serialise through {@link JsonValue}, so the web sees
 * {@code "ok"} / {@code "unavailable"} and {@code "credit"} / {@code "debit"} (BP-08), while this side stops passing
 * free-form text around.</p>
 *
 * <p>[MOCK-INTEGRACION-1] The former shapes (wallet name → cents, fixed Sauce/Junco/Ceibo catalog, ARS only) are kept
 * in {@code infrastructure.mock.Integration1QueryFixtures}, not deleted.</p>
 */
public final class QueryResponses {

    /** Provider status in a query: it answered, or it did not (timeout, 5xx, circuit open, malformed answer). */
    public enum ProviderAvailability {
        OK,
        UNAVAILABLE;

        @JsonValue
        public String json() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /** Direction of a movement; {@code cents} is negative for debits. */
    public enum MovementKind {
        CREDIT,
        DEBIT;

        @JsonValue
        public String json() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /** Lifecycle of a movement as the provider reports it. */
    public enum MovementStatus {
        COMPLETED,
        REJECTED,
        PENDING;

        @JsonValue
        public String json() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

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
     * @param stale the provider's update instant is older than {@code app.query.stale-after} (RF-16)
     */
    public record AccountBalance(
            String accountId,
            String maskedRef,
            String currency,
            BalanceType balanceType,
            Long cents,
            Instant updatedAt,
            boolean stale) {
    }

    /** Balances of one provider. Optional reason for unavailable balances:
     * {@code incomplete_response} for missing data or {@code circuit_open} for rejected reads.
     * Omitted for generic or mixed failures. */
    public record ProviderBalances(
            String providerId,
            String name,
            ProviderAvailability status,
            List<AccountBalance> accounts,
            @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
            String reason) {
        public ProviderBalances(String providerId, String name, ProviderAvailability status, List<AccountBalance> accounts) {
            this(providerId, name, status, accounts, null);
        }
    }

    /** Sum of current amounts per currency and type. Missing or stale contributions make it partial.
     * Groups without current amounts are omitted. Stale accounts retain their amount and timestamp. */
    public record BalanceTotal(String currency, BalanceType balanceType, long cents, boolean complete) {
    }

    public record BalanceSnapshot(
            Instant consultedAt,
            List<ProviderBalances> providers,
            List<BalanceTotal> totals) {
    }

    /**
     * One movement.
     *
     * @param id opaque public movement identifier, stable for the same link and provider
     */
    public record Movement(
            String id,
            String accountId,
            String title,
            MovementKind kind,
            MovementStatus status,
            Instant occurredAt,
            long cents,
            String currency) {
    }

    public record MovementHistory(
            Instant consultedAt,
            List<AccountRef> accounts,
            List<Movement> movements,
            List<String> unavailableProviders) {
    }
}
