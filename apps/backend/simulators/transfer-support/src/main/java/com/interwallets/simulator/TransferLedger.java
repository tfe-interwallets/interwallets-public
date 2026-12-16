package com.interwallets.simulator;

import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/** One transaction covers the receipt, the provider balance and its movement. */
public abstract class TransferLedger {
    protected final JdbcTemplate jdbc;

    protected TransferLedger(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public record Receipt(String status, String receipt, String rejection) {
    }

    public Receipt lookup(String account, UUID reference, String holder) {
        return jdbc.query("""
                SELECT status, receipt, rejection FROM operation_receipt
                WHERE reference = ? AND account = ? AND holder = ?
                """, (row, index) -> new Receipt(row.getString(1), row.getString(2), row.getString(3)),
                reference, account, holder).stream().findFirst().orElse(new Receipt("UNKNOWN", null, null));
    }

    @Transactional
    public Receipt apply(UUID reference, String kind, String account, long cents, String currency,
            UUID originalDebit, String holder) {
        if (reference == null || cents <= 0 || currency == null || holder == null
                || !java.util.Set.of("DEBIT", "CREDIT", "REFUND").contains(kind)
                || "REFUND".equals(kind) != (originalDebit != null) || reference.equals(originalDebit)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
        int inserted = jdbc.update("""
                INSERT INTO operation_receipt(reference, account, holder, kind, cents, currency, original_debit)
                VALUES (?, ?, ?, ?, ?, ?, ?) ON CONFLICT (reference) DO NOTHING
                """, reference, account, holder, kind, cents, currency, originalDebit);
        if (inserted == 0) {
            Integer matches = jdbc.queryForObject("""
                    SELECT count(*) FROM operation_receipt WHERE reference = ? AND account = ? AND holder = ?
                    AND kind = ? AND cents = ? AND currency = ? AND original_debit IS NOT DISTINCT FROM ?::uuid
                    """, Integer.class, reference, account, holder, kind, cents, currency, originalDebit);
            if (matches == null || matches != 1) {
                throw new ResponseStatusException(HttpStatus.CONFLICT);
            }
            return lookup(account, reference, holder);
        }

        if (!owns(account, holder, currency)) {
            return finish(reference, new Receipt("FAILED", null, "provider"));
        }

        if (originalDebit != null) {
            int marked = jdbc.update("""
                    UPDATE operation_receipt SET refunded = true WHERE reference = ? AND kind = 'DEBIT'
                    AND status = 'CONFIRMED' AND NOT refunded AND account = ? AND holder = ?
                    AND currency = ? AND cents = ?
                    """, originalDebit, account, holder, currency, cents);
            if (marked == 0) {
                return finish(reference, new Receipt("FAILED", null, "provider"));
            }
        }

        boolean debit = kind.equals("DEBIT");
        if (!adjustBalance(account, cents, debit)) {
            if (!debit) {
                throw new IllegalStateException("Missing balance for credited account");
            }
            return finish(reference, new Receipt("FAILED", null, "balance"));
        }
        String receipt = recordMovement(reference, account, cents, currency, debit);
        return finish(reference, new Receipt("CONFIRMED", receipt, null));
    }

    protected abstract boolean owns(String account, String holder, String currency);

    protected abstract boolean adjustBalance(String account, long cents, boolean debit);

    protected abstract String recordMovement(UUID reference, String account, long cents, String currency, boolean debit);

    private Receipt finish(UUID reference, Receipt result) {
        jdbc.update("UPDATE operation_receipt SET status = ?, receipt = ?, rejection = ? WHERE reference = ?",
                result.status(), result.receipt(), result.rejection(), reference);
        return result;
    }
}
