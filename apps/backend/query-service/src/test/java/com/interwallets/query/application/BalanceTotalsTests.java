package com.interwallets.query.application;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.interwallets.common.model.BalanceType;
import com.interwallets.query.api.QueryResponses.AccountBalance;
import com.interwallets.query.api.QueryResponses.BalanceTotal;
import com.interwallets.query.api.QueryResponses.ProviderAvailability;
import com.interwallets.query.api.QueryResponses.ProviderBalances;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

/** RF-10 and RF-18: totals only add comparable amounts and never count an unknown amount as zero. */
class BalanceTotalsTests {

    private static final Instant UPDATED_AT = Instant.parse("2026-12-12T10:00:00Z");

    @Test
    void addsOnlyTheSameCurrencyAndBalanceType() {
        List<BalanceTotal> totals = BalanceTotals.of(List.of(
                provider("sim-a", known("a1", "ARS", BalanceType.AVAILABLE, 1_000),
                        known("a2", "USD", BalanceType.AVAILABLE, 300)),
                provider("sim-b", known("b1", "USD", BalanceType.LEDGER, 700),
                        known("b2", "ARS", BalanceType.AVAILABLE, 500))));

        assertEquals(List.of(
                new BalanceTotal("ARS", BalanceType.AVAILABLE, 1_500, true),
                new BalanceTotal("USD", BalanceType.AVAILABLE, 300, true),
                new BalanceTotal("USD", BalanceType.LEDGER, 700, true)), totals);
    }

    @Test
    void anUnknownAmountMakesEveryTotalOfItsCurrencyIncomplete() {
        List<BalanceTotal> totals = BalanceTotals.of(List.of(
                provider("sim-a", known("a1", "USD", BalanceType.AVAILABLE, 300),
                        known("a2", "ARS", BalanceType.AVAILABLE, 1_000)),
                unavailable("sim-b", "USD")));

        assertEquals(List.of(
                new BalanceTotal("USD", BalanceType.AVAILABLE, 300, false),
                new BalanceTotal("ARS", BalanceType.AVAILABLE, 1_000, true)), totals);
    }

    @Test
    void noKnownAmountMeansNoTotal() {
        assertEquals(List.of(), BalanceTotals.of(List.of(unavailable("sim-b", "EUR"))));
    }

    private static ProviderBalances provider(String id, AccountBalance... accounts) {
        return new ProviderBalances(id, id, ProviderAvailability.OK, List.of(accounts));
    }

    private static ProviderBalances unavailable(String id, String currency) {
        return new ProviderBalances(id, id, ProviderAvailability.UNAVAILABLE,
                List.of(new AccountBalance(id + "-1", "****0001", currency, null, null, null, false)));
    }

    private static AccountBalance known(String id, String currency, BalanceType type, long cents) {
        return new AccountBalance(id, "****" + id, currency, type, cents, UPDATED_AT, false);
    }
}
