package com.interwallets.query.application;

import com.interwallets.common.model.BalanceType;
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
 *   <li>Stale amounts stay on accounts. Only groups with current amounts have totals (RNF-13).</li>
 * </ul>
 */
public final class BalanceTotals {

    private BalanceTotals() {
    }

    public static List<BalanceTotal> of(List<ProviderBalances> providers) {
        Set<Key> staleGroups = new HashSet<>();
        Map<Key, Long> sums = new LinkedHashMap<>();
        Set<String> incompleteCurrencies = new HashSet<>();
        for (ProviderBalances provider : providers) {
            for (AccountBalance account : provider.accounts()) {
                if (account.cents() == null || account.balanceType() == null) {
                    incompleteCurrencies.add(account.currency());
                    continue;
                }
                Key key = new Key(account.currency(), account.balanceType());
                if (account.stale()) {
                    staleGroups.add(key);
                } else {
                    sums.merge(key, account.cents(), Long::sum);
                }
            }
        }
        List<BalanceTotal> totals = new ArrayList<>();
        sums.forEach((key, sum) -> totals.add(
                new BalanceTotal(key.currency(), key.balanceType(), sum,
                        !incompleteCurrencies.contains(key.currency()) && !staleGroups.contains(key))));
        return totals;
    }

    private record Key(String currency, BalanceType balanceType) {
    }
}
