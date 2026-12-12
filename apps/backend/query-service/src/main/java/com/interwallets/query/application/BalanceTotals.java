package com.interwallets.query.application;

import com.interwallets.query.api.QueryResponses.AccountBalance;
import com.interwallets.query.api.QueryResponses.BalanceTotal;
import com.interwallets.query.api.QueryResponses.ProviderBalances;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Consolidation rule of RF-10 and RF-18, shared by the real read model and the mock.
 *
 * <ul>
 *   <li>Only amounts of the same currency AND balance type are added (AVAILABLE and LEDGER are never mixed).</li>
 *   <li>An unknown amount is never counted as zero: it makes the totals of its currency incomplete. Its balance
 *       type is unknown too, so every total of that currency is marked incomplete.</li>
 *   <li>Totals keep the order in which their currency and type first appear.</li>
 * </ul>
 */
public final class BalanceTotals {

    private BalanceTotals() {
    }

    public static List<BalanceTotal> of(List<ProviderBalances> providers) {
        Map<String, long[]> sums = new LinkedHashMap<>();
        Set<String> incompleteCurrencies = new HashSet<>();
        for (ProviderBalances provider : providers) {
            for (AccountBalance account : provider.accounts()) {
                if (account.cents() == null || account.balanceType() == null) {
                    incompleteCurrencies.add(account.currency());
                    continue;
                }
                sums.computeIfAbsent(key(account.currency(), account.balanceType()), k -> new long[1])[0]
                        += account.cents();
            }
        }
        List<BalanceTotal> totals = new ArrayList<>();
        sums.forEach((key, sum) -> {
            String[] parts = key.split("\\|", 2);
            totals.add(new BalanceTotal(parts[0], parts[1], sum[0], !incompleteCurrencies.contains(parts[0])));
        });
        return totals;
    }

    private static String key(String currency, String balanceType) {
        return currency + "|" + balanceType;
    }
}
