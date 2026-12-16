package com.interwallets.simb.application;

import com.interwallets.simulator.TransferLedger;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

@Service
public class OperationLedger extends TransferLedger {
    public OperationLedger(JdbcTemplate jdbc) {
        super(jdbc);
    }

    @Override
    protected boolean owns(String account, String holder, String currency) {
        return Boolean.TRUE.equals(jdbc.queryForObject("""
                SELECT EXISTS (SELECT 1 FROM wallet WHERE acct = ? AND owner_ref = ? AND ccy = ?)
                """, Boolean.class, account, holder, currency));
    }

    @Override
    protected boolean adjustBalance(String account, long cents, boolean debit) {
        int changed = jdbc.update("""
                UPDATE wallet_balance SET ledger_minor = ledger_minor + ?, as_of = ?
                WHERE acct = ? AND ledger_minor >= ?
                """, debit ? -cents : cents, System.currentTimeMillis(), account, debit ? cents : 0L);
        return changed == 1;
    }

    @Override
    protected String recordMovement(UUID reference, String account, long cents, String currency, boolean debit) {
        String receipt = "B-" + reference;
        jdbc.update("""
                INSERT INTO wallet_txn(txn, acct, amt_minor, ccy, kind, posted_ms, memo)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """, receipt, account, cents, currency, debit ? "D" : "C", System.currentTimeMillis(), reference.toString());
        return receipt;
    }
}
