package com.interwallets.sima.api;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import com.interwallets.sima.application.OperationLedger;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.server.ResponseStatusException;
import com.interwallets.sima.infrastructure.control.SimControlState;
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
 * Contract A: {@code /accounts}, offset pagination, amounts as decimal strings and instants in
 * ISO-8601. Balance type is AVAILABLE.
 */
@RestController
@RequestMapping("/accounts")
public class SimAAccountController {

    private static final Instant STALE_INSTANT = Instant.parse("2025-01-01T00:00:00Z");

    private final OperationLedger ledger;
    private final JdbcTemplate jdbcTemplate;
    private final SimControlState controlState;

    public SimAAccountController(JdbcTemplate jdbcTemplate, SimControlState controlState, OperationLedger ledger) {
        this.ledger = ledger;
        this.jdbcTemplate = jdbcTemplate;
        this.controlState = controlState;
    }

    @GetMapping
    public Map<String, Object> accounts(
            @RequestParam(defaultValue = "0") int offset,
            @RequestParam(defaultValue = "20") int limit) {
        Long total = jdbcTemplate.queryForObject("SELECT count(*) FROM sim_a_account", Long.class);
        List<Map<String, Object>> items = jdbcTemplate.query(
                """
                SELECT id, holder_ref, currency, label
                FROM sim_a_account
                ORDER BY id
                OFFSET ? LIMIT ?
                """,
                (rs, rowNum) -> {
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("accountId", rs.getString("id"));
                    item.put("holderRef", rs.getString("holder_ref"));
                    item.put("currency", rs.getString("currency"));
                    item.put("label", rs.getString("label"));
                    return item;
                },
                offset, limit);
        if (controlState.isIncomplete() && !items.isEmpty()) {
            items.get(0).remove("accountId");
        }
        return Map.of(
                "items", items,
                "page", Map.of("offset", offset, "limit", limit, "total", total == null ? 0 : total));
    }

    @GetMapping("/{accountId}/balance")
    public Map<String, Object> balance(@PathVariable String accountId) {
        Map<String, Object> row = jdbcTemplate.queryForMap(
                """
                SELECT b.available_amount, b.updated_at, a.currency
                FROM sim_a_balance b
                JOIN sim_a_account a ON a.id = b.account_id
                WHERE b.account_id = ?
                """,
                accountId);
        Instant updatedAt = controlState.isStaleData()
                ? STALE_INSTANT
                : ((Timestamp) row.get("updated_at")).toInstant();
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("accountId", accountId);
        body.put("currency", row.get("currency"));
        if (!controlState.isIncomplete()) {
            body.put("available", decimal(row.get("available_amount")));
        }
        body.put("updatedAt", updatedAt.toString());
        return body;
    }

    @GetMapping("/{accountId}/movements")
    public Map<String, Object> movements(
            @PathVariable String accountId,
            @RequestParam(required = false) Instant from,
            @RequestParam(required = false) Instant to,
            @RequestParam(defaultValue = "0") int offset,
            @RequestParam(defaultValue = "20") int limit) {
        Timestamp fromTs = from == null ? null : Timestamp.from(from);
        Timestamp toTs = to == null ? null : Timestamp.from(to);
        List<Map<String, Object>> items = jdbcTemplate.query(
                """
                SELECT id, amount, currency, direction, occurred_at, description
                FROM sim_a_movement
                WHERE account_id = ?
                  AND (CAST(? AS timestamptz) IS NULL OR occurred_at >= CAST(? AS timestamptz))
                  AND (CAST(? AS timestamptz) IS NULL OR occurred_at <= CAST(? AS timestamptz))
                ORDER BY occurred_at DESC, id
                OFFSET ? LIMIT ?
                """,
                (rs, rowNum) -> {
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("movementId", rs.getString("id"));
                    item.put("amount", rs.getBigDecimal("amount").setScale(4, RoundingMode.UNNECESSARY).toPlainString());
                    item.put("currency", rs.getString("currency"));
                    item.put("direction", rs.getString("direction"));
                    item.put("occurredAt", rs.getTimestamp("occurred_at").toInstant().toString());
                    item.put("description", rs.getString("description"));
                    return item;
                },
                accountId, fromTs, fromTs, toTs, toTs, offset, limit);
        if (controlState.isIncomplete() && !items.isEmpty()) {
            // RF-39/RNF-13 probe: omit a required field so the consumer must not present it as complete.
            items.get(0).remove("amount");
        }
        return Map.of(
                "accountId", accountId,
                "items", items,
                "page", Map.of("offset", offset, "limit", limit));
    }

    @PostMapping("/{accountId}/debit")
    public Map<String, Object> debit(@PathVariable String accountId,
            @RequestBody SimAOperationRequest request, @RequestHeader("X-Holder") String holder) {
        return apply(accountId, request, "DEBIT", holder);
    }

    @PostMapping("/{accountId}/credit")
    public Map<String, Object> credit(@PathVariable String accountId,
            @RequestBody SimAOperationRequest request, @RequestHeader("X-Holder") String holder) {
        return apply(accountId, request, "CREDIT", holder);
    }

    @PostMapping("/{accountId}/refund")
    public Map<String, Object> refund(@PathVariable String accountId,
            @RequestBody SimAOperationRequest request, @RequestHeader("X-Holder") String holder) {
        return apply(accountId, request, "REFUND", holder);
    }

    @GetMapping("/{accountId}/operations/{reference}")
    public Map<String, Object> lookup(@PathVariable String accountId, @PathVariable UUID reference,
            @RequestHeader("X-Holder") String holder) {
        return response(ledger.lookup(accountId, reference, holder));
    }

    private Map<String, Object> apply(String account, SimAOperationRequest request, String kind, String holder) {
        try {
            return response(ledger.apply(UUID.fromString(request.reference()), kind, account,
                    request.amount().movePointRight(2).longValueExact(), request.currency(), request.originalDebit(), holder));
        } catch (IllegalArgumentException | ArithmeticException | NullPointerException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "invalid_operation", ex);
        }
    }

    private Map<String, Object> response(OperationLedger.Receipt result) {
        return switch (result.status()) {
            case "CONFIRMED" -> Map.of("providerRef", result.receipt(), "status", "ACCEPTED");
            case "FAILED" -> Map.of("status", "REJECTED", "reason", result.rejection());
            default -> Map.of("status", "UNKNOWN");
        };
    }

    private static String decimal(Object value) {
        return ((BigDecimal) value).setScale(4, RoundingMode.UNNECESSARY).toPlainString();
    }

    @ExceptionHandler(EmptyResultDataAccessException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public Map<String, Object> notFound() {
        return Map.of("error", "account_not_found");
    }
}
