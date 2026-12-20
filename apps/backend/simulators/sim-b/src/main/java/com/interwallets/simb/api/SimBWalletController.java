package com.interwallets.simb.api;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import com.interwallets.simb.application.OperationLedger;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.server.ResponseStatusException;
import com.interwallets.simb.infrastructure.control.SimControlState;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Contract B: {@code /v1/wallets}, cursor pagination, {@code acct}/{@code ccy} field names,
 * amounts in minor units, timestamps in epoch millis, LEDGER balance.
 */
@RestController
@RequestMapping("/v1/wallets")
public class SimBWalletController {

    private static final long STALE_EPOCH_MS = 1735689600000L; // 2025-01-01T00:00:00Z

    private final OperationLedger ledger;
    private final JdbcTemplate jdbcTemplate;
    private final SimControlState controlState;

    public SimBWalletController(JdbcTemplate jdbcTemplate, SimControlState controlState, OperationLedger ledger) {
        this.ledger = ledger;
        this.jdbcTemplate = jdbcTemplate;
        this.controlState = controlState;
    }

    @GetMapping
    public Map<String, Object> wallets(
            @RequestParam(required = false) String cursor,
            @RequestParam(defaultValue = "10") int limit) {
        String after = cursor == null || cursor.isBlank() ? "" : cursor;
        List<Map<String, Object>> results = jdbcTemplate.query(
                """
                SELECT acct, owner_ref, ccy
                FROM wallet
                WHERE acct > ?
                ORDER BY acct
                LIMIT ?
                """,
                (rs, rowNum) -> {
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("acct", rs.getString("acct"));
                    item.put("owner", rs.getString("owner_ref"));
                    item.put("ccy", rs.getString("ccy"));
                    return item;
                },
                after, limit);
        if (controlState.isIncomplete() && !results.isEmpty()) {
            results.get(0).remove("acct");
        }
        String nextCursor = results.size() == limit
                ? String.valueOf(results.get(results.size() - 1).get("acct"))
                : null;
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("results", results);
        body.put("next_cursor", nextCursor);
        return body;
    }

    @GetMapping("/{acct}/balance")
    public Map<String, Object> balance(@PathVariable String acct) {
        Map<String, Object> row = jdbcTemplate.queryForMap(
                """
                SELECT b.ledger_minor, b.as_of, w.ccy
                FROM wallet_balance b
                JOIN wallet w ON w.acct = b.acct
                WHERE b.acct = ?
                """,
                acct);
        long asOf = controlState.isStaleData()
                ? STALE_EPOCH_MS
                : ((Number) row.get("as_of")).longValue();
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("acct", acct);
        if (!controlState.isIncomplete()) {
            body.put("ledger_minor", ((Number) row.get("ledger_minor")).longValue());
        }
        body.put("ccy", row.get("ccy"));
        body.put("as_of", asOf);
        body.put("balance_type", "LEDGER");
        return body;
    }

    @GetMapping("/{acct}/movements")
    public Map<String, Object> movements(
            @PathVariable String acct,
            @RequestParam(required = false) String cursor,
            @RequestParam(defaultValue = "10") int limit) {
        String after = cursor == null || cursor.isBlank() ? "" : cursor;
        List<Map<String, Object>> results = jdbcTemplate.query(
                """
                SELECT txn, amt_minor, ccy, kind, posted_ms, memo
                FROM wallet_txn
                WHERE acct = ? AND txn > ?
                ORDER BY txn
                LIMIT ?
                """,
                (rs, rowNum) -> {
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("txn", rs.getString("txn"));
                    item.put("amt_minor", rs.getLong("amt_minor"));
                    item.put("ccy", rs.getString("ccy"));
                    item.put("kind", rs.getString("kind"));
                    item.put("posted_ms", rs.getLong("posted_ms"));
                    item.put("memo", rs.getString("memo"));
                    return item;
                },
                acct, after, limit);
        if (controlState.isIncomplete() && !results.isEmpty()) {
            // RF-39/RNF-13 probe: omit a required field so the consumer must not present it as complete.
            results.get(0).remove("amt_minor");
        }
        String nextCursor = results.size() == limit
                ? String.valueOf(results.get(results.size() - 1).get("txn"))
                : null;
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("acct", acct);
        body.put("results", results);
        body.put("next_cursor", nextCursor);
        return body;
    }

    @PostMapping("/{acct}/debit")
    public Map<String, Object> debit(@PathVariable String acct,
            @RequestBody SimBOperationRequest request, @RequestHeader("X-Holder") String holder) {
        return apply(acct, request, "DEBIT", holder);
    }

    @PostMapping("/{acct}/credit")
    public Map<String, Object> credit(@PathVariable String acct,
            @RequestBody SimBOperationRequest request, @RequestHeader("X-Holder") String holder) {
        return apply(acct, request, "CREDIT", holder);
    }

    @PostMapping("/{acct}/refund")
    public Map<String, Object> refund(@PathVariable String acct,
            @RequestBody SimBOperationRequest request, @RequestHeader("X-Holder") String holder) {
        return apply(acct, request, "REFUND", holder);
    }

    @GetMapping("/{acct}/operations/{reference}")
    public Map<String, Object> lookup(@PathVariable String acct, @PathVariable UUID reference,
            @RequestHeader("X-Holder") String holder) {
        return response(ledger.lookup(acct, reference, holder));
    }

    private Map<String, Object> apply(String account, SimBOperationRequest request, String kind, String holder) {
        try {
            return response(ledger.apply(UUID.fromString(request.ref()), kind, account,
                    request.amountMinor(), request.ccy(), request.originalDebit(), holder));
        } catch (IllegalArgumentException | ArithmeticException | NullPointerException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "invalid_operation", ex);
        }
    }

    private Map<String, Object> response(OperationLedger.Receipt result) {
        return switch (result.status()) {
            case "CONFIRMED" -> Map.of("provider_ref", result.receipt(), "state", "OK");
            case "FAILED" -> Map.of("state", "REJECTED", "reason", result.rejection());
            default -> Map.of("state", "UNKNOWN");
        };
    }

    @ExceptionHandler(EmptyResultDataAccessException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public Map<String, Object> notFound() {
        return Map.of("error", "wallet_not_found");
    }
}
