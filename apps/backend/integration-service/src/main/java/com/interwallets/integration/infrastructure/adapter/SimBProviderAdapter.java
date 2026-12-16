package com.interwallets.integration.infrastructure.adapter;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.interwallets.common.model.Account;
import com.interwallets.common.model.Balance;
import com.interwallets.common.model.BalanceType;
import com.interwallets.common.model.Movement;
import com.interwallets.common.model.MovementDirection;
import com.interwallets.common.model.ProviderError;
import com.interwallets.integration.domain.port.OperationOutcome;
import com.interwallets.integration.domain.port.ProviderAdapter;
import com.interwallets.integration.domain.port.ProviderCapabilityDescriptor;
import com.interwallets.integration.domain.port.ProviderOperation;
import com.interwallets.integration.domain.port.ProviderOperationResult;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Currency;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.springframework.web.client.RestClient;

/**
 * Provider B: {@code /v1/wallets}, cursor pagination, {@code acct}/{@code ccy} field names, amounts in minor units,
 * epoch millis, LEDGER balance.
 *
 * <p>Integración 3 implements the reads (balances and movements). sim-b does not filter movements by date, so the
 * adapter filters {@code [from, to]} itself. Accounts and the writes are still stubs.</p>
 */
public class SimBProviderAdapter implements ProviderAdapter {

    public static final String PROVIDER_CODE = "sim-b";

    static final int PAGE_SIZE = 50;
    static final int MAX_PAGES = 40;

    private final RestClient rest;
    private final OperationClient operations;
    private final ProviderReads reads = new ProviderReads(PROVIDER_CODE);

    /** @param rest client with the base URL and the timeouts of {@code app.providers.sim-b} */
    public SimBProviderAdapter(RestClient rest) {
        this.rest = rest;
        operations = new OperationClient(rest, "/v1/wallets/{id}", "state", "OK", "provider_ref");
    }

    @Override
    public String providerCode() {
        return PROVIDER_CODE;
    }

    @Override
    public List<Account> accounts(String externalUserId) {
        // TODO: GET /v1/wallets?cursor=&limit= and map to Account.
        return List.of();
    }

    @Override
    public List<Balance> balances(String externalAccountId) {
        BalanceBody body = reads.call(() -> rest.get()
                .uri("/v1/wallets/{acct}/balance", externalAccountId)
                .retrieve()
                .body(BalanceBody.class));
        reads.sameAccount(externalAccountId, body.acct());
        if (body.balanceType() != null && !"LEDGER".equals(body.balanceType())) {
            throw reads.malformed("unexpected balance_type " + body.balanceType());
        }
        Currency currency = reads.currency(body.ccy());
        return List.of(new Balance(
                externalAccountId,
                PROVIDER_CODE,
                reads.minor(body.ledgerMinor(), currency, "ledger_minor"),
                currency.getCurrencyCode(),
                BalanceType.LEDGER,
                reads.epochMillis(body.asOf(), "as_of")));
    }

    @Override
    public List<Movement> movements(String externalAccountId, Instant from, Instant to) {
        List<Movement> movements = new ArrayList<>();
        Set<String> cursors = new HashSet<>();
        String cursor = null;
        for (int page = 0; page < MAX_PAGES; page++) {
            String current = cursor;
            MovementsBody body = reads.call(() -> rest.get()
                    .uri(builder -> builder.path("/v1/wallets/{acct}/movements")
                            .queryParam("limit", PAGE_SIZE)
                            .queryParamIfPresent("cursor", Optional.ofNullable(current))
                            .build(externalAccountId))
                    .retrieve()
                    .body(MovementsBody.class));
            reads.sameAccount(externalAccountId, body.acct());
            List<MovementItem> results = reads.required(body.results(), "results");
            reads.pageSize(results.size(), PAGE_SIZE);
            for (MovementItem item : results) {
                Movement movement = movement(externalAccountId, item);
                if (within(movement.occurredAt(), from, to)) {
                    movements.add(movement);
                }
            }
            cursor = body.nextCursor();
            if (cursor == null || cursor.isBlank()) {
                return movements;
            }
            if (!cursors.add(cursor)) {
                throw reads.malformed("repeated cursor " + cursor);
            }
        }
        throw reads.malformed("more than " + MAX_PAGES + " pages of movements");
    }

    private static boolean within(Instant instant, Instant from, Instant to) {
        return (from == null || !instant.isBefore(from)) && (to == null || !instant.isAfter(to));
    }

    private Movement movement(String accountId, MovementItem item) {
        Currency currency = reads.currency(item.ccy());
        return new Movement(
                reads.required(item.txn(), "txn"),
                accountId,
                reads.minor(item.amtMinor(), currency, "amt_minor"),
                currency.getCurrencyCode(),
                direction(item.kind()),
                reads.epochMillis(item.postedMs(), "posted_ms"),
                item.memo());
    }

    private MovementDirection direction(String kind) {
        return switch (reads.required(kind, "kind")) {
            case "D" -> MovementDirection.DEBIT;
            case "C" -> MovementDirection.CREDIT;
            default -> throw reads.malformed("invalid kind " + kind);
        };
    }

    /** {@code GET /v1/wallets/{acct}/balance}. */
    @JsonIgnoreProperties(ignoreUnknown = true)
    record BalanceBody(
            String acct,
            @JsonProperty("ledger_minor") Long ledgerMinor,
            String ccy,
            @JsonProperty("as_of") Long asOf,
            @JsonProperty("balance_type") String balanceType) {
    }

    /** {@code GET /v1/wallets/{acct}/movements}. */
    @JsonIgnoreProperties(ignoreUnknown = true)
    record MovementsBody(
            String acct,
            List<MovementItem> results,
            @JsonProperty("next_cursor") String nextCursor) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record MovementItem(
            String txn,
            @JsonProperty("amt_minor") Long amtMinor,
            String ccy,
            String kind,
            @JsonProperty("posted_ms") Long postedMs,
            String memo) {
    }

    @Override
    public OperationOutcome execute(ProviderOperation op) {
        var body = new java.util.LinkedHashMap<String, Object>();
        body.put("amountMinor", op.cents());
        body.put("ccy", op.currency());
        body.put("ref", op.reference());
        return operations.execute(op, body);
    }

    @Override
    public OperationOutcome lookup(ProviderOperation op) {
        return operations.lookup(op);
    }

    @Override
    public ProviderOperationResult debit(
            String externalAccountId, BigDecimal amount, String currency, String reference) {
        // TODO: POST /v1/wallets/{acct}/debit.
        return new ProviderOperationResult(null, false, new ProviderError(
                PROVIDER_CODE, "NOT_IMPLEMENTED", "sim-b debit adapter is a skeleton", false, Instant.now()));
    }

    @Override
    public ProviderOperationResult credit(
            String externalAccountId, BigDecimal amount, String currency, String reference) {
        // TODO: POST /v1/wallets/{acct}/credit.
        return new ProviderOperationResult(null, false, new ProviderError(
                PROVIDER_CODE, "NOT_IMPLEMENTED", "sim-b credit adapter is a skeleton", false, Instant.now()));
    }

    @Override
    public List<ProviderCapabilityDescriptor> capabilities() {
        return List.of(
                new ProviderCapabilityDescriptor("accounts", "read", true, com.interwallets.integration.domain.AuthMode.API_KEY),
                new ProviderCapabilityDescriptor("balances", "read", true, com.interwallets.integration.domain.AuthMode.API_KEY),
                new ProviderCapabilityDescriptor("movements", "read", true, com.interwallets.integration.domain.AuthMode.API_KEY),
                new ProviderCapabilityDescriptor("transfers", "debit", true, com.interwallets.integration.domain.AuthMode.API_KEY),
                new ProviderCapabilityDescriptor("transfers", "credit", true, com.interwallets.integration.domain.AuthMode.API_KEY));
    }

    public Set<String> supportedOperations() {
        return Set.of("accounts:read", "balances:read", "movements:read", "transfers:debit", "transfers:credit");
    }
}
