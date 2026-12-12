package com.interwallets.query.application;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.interwallets.query.api.QueryResponses;
import com.interwallets.query.api.QueryResponses.AccountBalance;
import com.interwallets.query.api.QueryResponses.BalanceTotal;
import com.interwallets.query.api.QueryResponses.ProviderBalances;
import java.util.List;
import org.junit.jupiter.api.Test;

/** RF-10 and RF-18: totals only add comparable amounts and never count an unknown amount as zero. */
class BalanceTotalsTests {

    @Test
    void addsOnlyTheSameCurrencyAndBalanceType() {
        List<BalanceTotal> totals = BalanceTotals.of(List.of(
                provider("sim-a", known("a1", "ARS", "AVAILABLE", 1_000), known("a2", "USD", "AVAILABLE", 300)),
                provider("sim-b", known("b1", "USD", "LEDGER", 700), known("b2", "ARS", "AVAILABLE", 500))));

        assertEquals(List.of(
                new BalanceTotal("ARS", "AVAILABLE", 1_500, true),
                new BalanceTotal("USD", "AVAILABLE", 300, true),
                new BalanceTotal("USD", "LEDGER", 700, true)), totals);
    }

    @Test
    void anUnknownAmountMakesEveryTotalOfItsCurrencyIncomplete() {
        List<BalanceTotal> totals = BalanceTotals.of(List.of(
                provider("sim-a", known("a1", "USD", "AVAILABLE", 300), known("a2", "ARS", "AVAILABLE", 1_000)),
                unavailable("sim-b", "USD")));

        assertEquals(List.of(
                new BalanceTotal("USD", "AVAILABLE", 300, false),
                new BalanceTotal("ARS", "AVAILABLE", 1_000, true)), totals);
    }

    @Test
    void noKnownAmountMeansNoTotal() {
        assertEquals(List.of(), BalanceTotals.of(List.of(unavailable("sim-b", "EUR"))));
    }

    private static ProviderBalances provider(String id, AccountBalance... accounts) {
        return new ProviderBalances(id, id, QueryResponses.PROVIDER_OK, List.of(accounts));
    }

    private static ProviderBalances unavailable(String id, String currency) {
        return new ProviderBalances(id, id, QueryResponses.PROVIDER_UNAVAILABLE,
                List.of(new AccountBalance(id + "-1", "****0001", currency, null, null, null, false)));
    }

    private static AccountBalance known(String id, String currency, String type, long cents) {
        return new AccountBalance(id, "****" + id, currency, type, cents, "2026-12-12T10:00:00Z", false);
    }
}
