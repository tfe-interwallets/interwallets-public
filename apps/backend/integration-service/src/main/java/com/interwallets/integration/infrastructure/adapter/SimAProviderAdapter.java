package com.interwallets.integration.infrastructure.adapter;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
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
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.springframework.web.client.RestClient;

/**
 * Provider A: {@code /accounts}, offset pagination, amounts as decimal strings, ISO-8601 instants, AVAILABLE balance.
 *
 * <p>Integración 3 implements the reads (balances and movements). Resilience wraps these reads only, outside the
 * adapter ({@code ResilientProviderAdapter}). Accounts and the writes are still stubs.</p>
 */
public class SimAProviderAdapter implements ProviderAdapter {

    public static final String PROVIDER_CODE = "sim-a";

    /** Page size requested to sim-a; a shorter page is the last one. */
    static final int PAGE_SIZE = 50;
    /** Guard against a provider that never returns a short page (2000 movements). */
    static final int MAX_PAGES = 40;

    private final RestClient rest;
    private final OperationClient operations;
    private final ProviderReads reads = new ProviderReads(PROVIDER_CODE);

    /** @param rest client with the base URL and the timeouts of {@code app.providers.sim-a} */
    public SimAProviderAdapter(RestClient rest) {
        this.rest = rest;
        operations = new OperationClient(rest, "/accounts/{id}", "status", "ACCEPTED", "providerRef");
    }

    @Override
    public String providerCode() {
        return PROVIDER_CODE;
    }

    @Override
    public List<Account> accounts(String externalUserId) {
        // TODO: GET /accounts?offset=&limit= and map to Account.
        return List.of();
    }

    @Override
    public List<Balance> balances(String externalAccountId) {
        BalanceBody body = reads.call(() -> rest.get()
                .uri("/accounts/{id}/balance", externalAccountId)
                .retrieve()
                .body(BalanceBody.class));
        reads.sameAccount(externalAccountId, body.accountId());
        Currency currency = reads.currency(body.currency());
        return List.of(new Balance(
                externalAccountId,
                PROVIDER_CODE,
                reads.decimal(body.available(), "available"),
                currency.getCurrencyCode(),
                BalanceType.AVAILABLE,
                reads.instant(body.updatedAt(), "updatedAt")));
    }

    @Override
    public List<Movement> movements(String externalAccountId, Instant from, Instant to) {
        List<Movement> movements = new ArrayList<>();
        for (int page = 0; page < MAX_PAGES; page++) {
            int offset = page * PAGE_SIZE;
            MovementsBody body = reads.call(() -> rest.get()
                    .uri(builder -> builder.path("/accounts/{id}/movements")
                            .queryParam("offset", offset)
                            .queryParam("limit", PAGE_SIZE)
                            .queryParamIfPresent("from", Optional.ofNullable(from))
                            .queryParamIfPresent("to", Optional.ofNullable(to))
                            .build(externalAccountId))
                    .retrieve()
                    .body(MovementsBody.class));
            reads.sameAccount(externalAccountId, body.accountId());
            List<MovementItem> items = reads.required(body.items(), "items");
            reads.pageSize(items.size(), PAGE_SIZE);
            for (MovementItem item : items) {
                movements.add(movement(externalAccountId, item));
            }
            if (items.size() < PAGE_SIZE) {
                return movements;
            }
        }
        throw reads.malformed("more than " + MAX_PAGES + " pages of movements");
    }

    private Movement movement(String accountId, MovementItem item) {
        Currency currency = reads.currency(item.currency());
        return new Movement(
                reads.required(item.movementId(), "movementId"),
                accountId,
                reads.decimal(item.amount(), "amount"),
                currency.getCurrencyCode(),
                direction(item.direction()),
                reads.instant(item.occurredAt(), "occurredAt"),
                item.description());
    }

    private MovementDirection direction(String value) {
        return switch (reads.required(value, "direction")) {
            case "DEBIT" -> MovementDirection.DEBIT;
            case "CREDIT" -> MovementDirection.CREDIT;
            default -> throw reads.malformed("invalid direction " + value);
        };
    }

    /** {@code GET /accounts/{id}/balance}. */
    @JsonIgnoreProperties(ignoreUnknown = true)
    record BalanceBody(String accountId, String currency, String available, String updatedAt) {
    }

    /** {@code GET /accounts/{id}/movements}. */
    @JsonIgnoreProperties(ignoreUnknown = true)
    record MovementsBody(String accountId, List<MovementItem> items) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record MovementItem(
            String movementId, String amount, String currency, String direction, String occurredAt,
            String description) {
    }

    @Override
    public OperationOutcome execute(ProviderOperation op) {
        var body = new java.util.LinkedHashMap<String, Object>();
        body.put("amount", BigDecimal.valueOf(op.cents(), 2));
        body.put("currency", op.currency());
        body.put("reference", op.reference());
        return operations.execute(op, body);
    }

    @Override
    public OperationOutcome lookup(ProviderOperation op) {
        return operations.lookup(op);
    }

    @Override
    public ProviderOperationResult debit(
            String externalAccountId, BigDecimal amount, String currency, String reference) {
        // TODO: POST /accounts/{id}/debit.
        return new ProviderOperationResult(null, false, new ProviderError(
                PROVIDER_CODE, "NOT_IMPLEMENTED", "sim-a debit adapter is a skeleton", false, Instant.now()));
    }

    @Override
    public ProviderOperationResult credit(
            String externalAccountId, BigDecimal amount, String currency, String reference) {
        // TODO: POST /accounts/{id}/credit.
        return new ProviderOperationResult(null, false, new ProviderError(
                PROVIDER_CODE, "NOT_IMPLEMENTED", "sim-a credit adapter is a skeleton", false, Instant.now()));
    }

    @Override
    public List<ProviderCapabilityDescriptor> capabilities() {
        return List.of(
                new ProviderCapabilityDescriptor("accounts", "read", true, com.interwallets.integration.domain.AuthMode.OAUTH2),
                new ProviderCapabilityDescriptor("balances", "read", true, com.interwallets.integration.domain.AuthMode.OAUTH2),
                new ProviderCapabilityDescriptor("movements", "read", true, com.interwallets.integration.domain.AuthMode.OAUTH2),
                new ProviderCapabilityDescriptor("transfers", "debit", true, com.interwallets.integration.domain.AuthMode.OAUTH2),
                new ProviderCapabilityDescriptor("transfers", "credit", true, com.interwallets.integration.domain.AuthMode.OAUTH2));
    }

    public Set<String> supportedOperations() {
        return Set.of("accounts:read", "balances:read", "movements:read", "transfers:debit", "transfers:credit");
    }
}
