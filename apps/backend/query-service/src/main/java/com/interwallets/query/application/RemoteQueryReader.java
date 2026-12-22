package com.interwallets.query.application;

import com.interwallets.common.model.Balance;
import com.interwallets.common.model.MovementDirection;
import com.interwallets.query.api.QueryResponses.AccountBalance;
import com.interwallets.query.api.QueryResponses.AccountRef;
import com.interwallets.query.api.QueryResponses.BalanceSnapshot;
import com.interwallets.query.api.QueryResponses.Movement;
import com.interwallets.query.api.QueryResponses.MovementHistory;
import com.interwallets.query.api.QueryResponses.MovementKind;
import com.interwallets.query.api.QueryResponses.MovementStatus;
import com.interwallets.query.api.QueryResponses.ProviderAvailability;
import com.interwallets.query.api.QueryResponses.ProviderBalances;
import java.math.BigDecimal;
import java.math.RoundingMode;
import io.micrometer.context.ContextSnapshotFactory;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Currency;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Function;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClientResponseException;

/**
 * Real read model (Integración 3): the accounts come from consent-service and each one is read from
 * integration-service, all in parallel on virtual threads within {@code app.query.budget}.
 *
 * <ul>
 *   <li>A read that fails or does not arrive in time leaves its amount unknown ({@code null}, never 0) and marks the
 *       provider unavailable (RF-18). The query still answers with what arrived.</li>
 *   <li>Totals follow {@link BalanceTotals} (same currency and balance type, RF-10).</li>
 *   <li>The web sees the id of the linked account in consent-service, never the provider account (RNF-41).</li>
 * </ul>
 */
public class RemoteQueryReader implements QueryReader {

    private static final Logger log = LoggerFactory.getLogger(RemoteQueryReader.class);

    private final ConsentAccounts consent;
    private final ProviderReads providers;
    private final QueryProperties properties;
    private final Clock clock;
    private final MovementIds movementIds;

    public RemoteQueryReader(
            ConsentAccounts consent, ProviderReads providers, QueryProperties properties, Clock clock, MovementIds movementIds) {
        this.movementIds = movementIds;
        this.consent = consent;
        this.providers = providers;
        this.properties = properties;
        this.clock = clock;
    }

    @Override
    public List<AccountRef> accounts(CallContext context) {
        return consent.activeAccounts(context).stream().map(RemoteQueryReader::ref).toList();
    }

    @Override
    public BalanceSnapshot balances(CallContext context) {
        long deadline = deadline();
        List<LinkedAccount> accounts = consent.activeAccounts(context);
        List<Optional<BalanceRead>> reads = fanOut(accounts,
                account -> readBalance(context, account),
                deadline);
        Instant now = now();
        Instant staleBefore = now.minus(properties.staleAfter());

        Map<String, ProviderBalances> byProvider = new LinkedHashMap<>();
        for (int index = 0; index < accounts.size(); index++) {
            LinkedAccount account = accounts.get(index);
            Optional<BalanceRead> read = reads.get(index);
            AccountBalance balance = read
                    .flatMap(BalanceRead::value)
                    .map(found -> known(account, found, staleBefore))
                    .orElseGet(() -> unknown(account));
            ProviderBalances current = byProvider.computeIfAbsent(account.providerCode(), code -> new ProviderBalances(
                    code, account.providerName(), ProviderAvailability.OK, new ArrayList<>()));
            current.accounts().add(balance);
            if (read.flatMap(BalanceRead::value).isEmpty()) {
                // Only report a specific cause when all failed reads agree.
                String reason = read.map(BalanceRead::reason).orElse(null);
                if (current.status() == ProviderAvailability.UNAVAILABLE
                        && !java.util.Objects.equals(current.reason(), reason)) {
                    reason = null;
                }
                byProvider.put(account.providerCode(), new ProviderBalances(
                        current.providerId(), current.name(), ProviderAvailability.UNAVAILABLE, current.accounts(),
                        reason));
            }
        }
        List<ProviderBalances> result = byProvider.values().stream()
                .map(provider -> new ProviderBalances(
                        provider.providerId(), provider.name(), provider.status(), List.copyOf(provider.accounts()), provider.reason()))
                .toList();
        return new BalanceSnapshot(now, result, BalanceTotals.of(result));
    }

    @Override
    public MovementHistory movements(CallContext context, Instant from, Instant to) {
        long deadline = deadline();
        List<LinkedAccount> accounts = consent.activeAccounts(context);
        List<Optional<List<com.interwallets.common.model.Movement>>> reads = fanOut(accounts,
                account -> providers.movements(
                        context, account.providerCode(), account.externalAccountId(), from, to),
                deadline);

        List<Movement> movements = new ArrayList<>();
        Set<String> unavailable = new LinkedHashSet<>();
        for (int index = 0; index < accounts.size(); index++) {
            LinkedAccount account = accounts.get(index);
            Optional<List<com.interwallets.common.model.Movement>> read = reads.get(index);
            if (read.isEmpty()) {
                unavailable.add(account.providerCode());
                continue;
            }
            for (com.interwallets.common.model.Movement movement : read.get()) {
                movements.add(movement(account, movement));
            }
        }
        // [?] D-02 (provisional): newest first, then by account and id (MovementOrder).
        movements.sort(MovementOrder.NEWEST_FIRST);
        if (movements.size() > properties.maxMovements()) {
            // BP-05: hard cap. They were already ordered, so the newest are kept; no response field is added yet.
            log.warn(
                    "Truncating {} movements to app.query.max-movements={}",
                    movements.size(),
                    properties.maxMovements());
            movements = new ArrayList<>(movements.subList(0, properties.maxMovements()));
        }
        return new MovementHistory(
                now(),
                accounts.stream().map(RemoteQueryReader::ref).toList(),
                List.copyOf(movements),
                List.copyOf(unavailable));
    }

    /**
     * One read per account in parallel within the remaining query budget. The result keeps the order of
     * {@code accounts}; an empty slot is a read that failed as unavailable or did not finish before {@code deadline}
     * (it is cancelled).
     */
    private <T> List<Optional<T>> fanOut(
            List<LinkedAccount> accounts, Function<LinkedAccount, T> read, long deadline) {
        if (accounts.isEmpty()) {
            return List.of();
        }
        if (deadline - System.nanoTime() <= 0) {
            log.warn("Query budget exhausted before reading {} provider account(s)", accounts.size());
            return Collections.nCopies(accounts.size(), Optional.empty());
        }
        // Capture once per query. Restore the caller's observation only for the lifetime of each task.
        var snapshot = ContextSnapshotFactory.builder().build().captureAll();
        ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();
        try {
            List<Future<T>> futures = accounts.stream()
                    .map(account -> executor.submit(() -> {
                        try (var scope = snapshot.setThreadLocals()) {
                            return read.apply(account);
                        }
                    }))
                    .toList();
            List<Optional<T>> results = new ArrayList<>(futures.size());
            for (int index = 0; index < futures.size(); index++) {
                results.add(await(futures.get(index), deadline, accounts.get(index)));
            }
            return results;
        } finally {
            // Never wait for the stragglers: the answer goes out with what arrived.
            executor.shutdownNow();
        }
    }

    private record BalanceRead(Optional<Balance> value, String reason) {}

    private BalanceRead readBalance(CallContext context, LinkedAccount account) {
        try {
            Optional<Balance> value = providers.balances(context, account.providerCode(), account.externalAccountId())
                    .stream().findFirst();
            return new BalanceRead(value, value.isEmpty() ? "incomplete_response" : null);
        } catch (ProviderReadException.CircuitOpen rejected) {
            return new BalanceRead(Optional.empty(), "circuit_open");
        }
    }

    private long deadline() {
        return System.nanoTime() + properties.budget().toNanos();
    }

    private static <T> Optional<T> await(Future<T> future, long deadline, LinkedAccount account) {
        try {
            long remaining = Math.max(0, deadline - System.nanoTime());
            return Optional.ofNullable(future.get(remaining, TimeUnit.NANOSECONDS));
        } catch (TimeoutException ex) {
            future.cancel(true);
            log.warn("Read of {} account {} did not finish within the budget", account.providerCode(), account.id());
        } catch (ExecutionException ex) {
            Throwable cause = ex.getCause();
            if (isProviderFailure(cause)) {
                log.warn("Read of {} account {} failed: {}", account.providerCode(), account.id(), cause.getMessage());
            } else {
                log.error("Unexpected failure reading {} account {}", account.providerCode(), account.id(), cause);
                rethrow(cause == null ? ex : cause);
            }
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }
        return Optional.empty();
    }

    private static boolean isProviderFailure(Throwable cause) {
        if (cause instanceof ProviderReadException || cause instanceof ResourceAccessException) {
            return true;
        }
        if (cause instanceof RestClientResponseException responseEx) {
            int status = responseEx.getStatusCode().value();
            return status != 401 && status != 403;
        }
        return false;
    }

    private static void rethrow(Throwable cause) {
        if (cause instanceof RuntimeException runtimeEx) {
            throw runtimeEx;
        }
        if (cause instanceof Error error) {
            throw error;
        }
        throw new IllegalStateException("Unexpected failure during provider read", cause);
    }

    private static AccountRef ref(LinkedAccount account) {
        return new AccountRef(
                account.id(), account.providerCode(), account.providerName(), account.maskedRef(), account.currency());
    }

    private static AccountBalance known(LinkedAccount account, Balance balance, Instant staleBefore) {
        Instant updatedAt = balance.updatedAt();
        return new AccountBalance(
                account.id(),
                account.maskedRef(),
                balance.currency(),
                balance.type(),
                cents(balance.amount(), balance.currency()),
                updatedAt,
                updatedAt != null && updatedAt.isBefore(staleBefore));
    }

    private static AccountBalance unknown(LinkedAccount account) {
        return new AccountBalance(account.id(), account.maskedRef(), account.currency(), null, null, null, false);
    }

    private Movement movement(LinkedAccount account, com.interwallets.common.model.Movement movement) {
        boolean debit = movement.direction() == MovementDirection.DEBIT;
        long cents = cents(movement.amount(), movement.currency());
        String description = movement.description();
        return new Movement(
                movementIds.publicId(account, movement.externalMovementId()),
                account.id(),
                description == null || description.isBlank() ? (debit ? "Débito" : "Crédito") : description,
                debit ? MovementKind.DEBIT : MovementKind.CREDIT,
                MovementStatus.COMPLETED,
                movement.occurredAt(),
                debit ? -cents : cents,
                movement.currency());
    }

    /** Amount in the minor unit of its currency (2 decimals for ARS, USD and EUR). */
    static long cents(BigDecimal amount, String currency) {
        int digits = Math.max(Currency.getInstance(currency).getDefaultFractionDigits(), 0);
        return amount.movePointRight(digits).setScale(0, RoundingMode.HALF_EVEN).longValueExact();
    }

    private Instant now() {
        return clock.instant().truncatedTo(ChronoUnit.SECONDS);
    }
}
