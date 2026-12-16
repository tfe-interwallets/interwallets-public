package com.interwallets.sima.application;

import com.interwallets.simulator.TransferLedger;
import java.math.BigDecimal;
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
                SELECT EXISTS (SELECT 1 FROM sim_a_account WHERE id = ? AND holder_ref = ? AND currency = ?)
                """, Boolean.class, account, holder, currency));
    }

    @Override
    protected boolean adjustBalance(String account, long cents, boolean debit) {
        BigDecimal amount = BigDecimal.valueOf(cents, 2);
        int changed = jdbc.update("""
                UPDATE sim_a_balance SET available_amount = available_amount + ?, updated_at = now()
                WHERE account_id = ? AND available_amount >= ?
                """, debit ? amount.negate() : amount, account, debit ? amount : BigDecimal.ZERO);
        return changed == 1;
    }

    @Override
    protected String recordMovement(UUID reference, String account, long cents, String currency, boolean debit) {
        BigDecimal amount = BigDecimal.valueOf(cents, 2);
        String receipt = "A-" + reference;
        jdbc.update("""
                INSERT INTO sim_a_movement(id, account_id, amount, currency, direction, occurred_at, description)
                VALUES (?, ?, ?, ?, ?, now(), ?)
                """, receipt, account, amount, currency, debit ? "DEBIT" : "CREDIT", reference.toString());
        return receipt;
    }
}
