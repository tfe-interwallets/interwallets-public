package com.interwallets.transfer.application;

import com.interwallets.transfer.application.port.TransferAccounts;
import com.interwallets.transfer.application.port.TransferProvider;
import com.interwallets.transfer.domain.LegType;
import com.interwallets.transfer.domain.ProviderResult;
import java.math.BigDecimal;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/** Per-test wallet ledger. The synchronized balance check and update model an atomic provider write. */
final class WalletSimulator implements TransferAccounts, TransferProvider {

    enum Failure {
        REJECT, TIMEOUT_BEFORE, TIMEOUT_AFTER
    }

    private final Map<UUID, Account> accounts = new HashMap<>();
    private final Map<Account, BigDecimal> balances = new HashMap<>();
    private final Map<UUID, ProviderResult> receipts = new HashMap<>();
    private final Map<LegType, Failure> failures = new EnumMap<>(LegType.class);
    private final Map<LegType, Integer> calls = new EnumMap<>(LegType.class);
    private int lookups;
    private int inconclusiveLookups;
    private volatile Runnable onLookup = () -> {};

    UUID revoked;

    @Override
    public Optional<Account> verify(String subject, UUID id, UUID orderId) {
        return id.equals(revoked) ? Optional.empty() : authorizedAccount(subject, id);
    }

    String owner;
    UUID source;
    UUID destination;

    @Override
    public synchronized void validateTransfer(Account source, Account destination, BigDecimal amount) {
        if (balances.get(source).compareTo(amount) < 0) {
            throw new TransferValidationException(TransferValidationException.Reason.INSUFFICIENT_FUNDS);
        }
    }

    void reset() {
        revoked = null;
        accounts.clear();
        balances.clear();
        receipts.clear();
        failures.clear();
        calls.clear();
        lookups = 0;
        inconclusiveLookups = 0;
        onLookup = () -> {};
        owner = "customer-" + UUID.randomUUID();
        source = link("A", "USD", "480.00");
        destination = link("B", "USD", "9876.54");
    }

    UUID link(String provider, String currency, String balance) {
        UUID id = UUID.randomUUID();
        Account account = new Account(provider, id.toString(), currency, owner);
        accounts.put(id, account);
        balances.put(account, new BigDecimal(balance));
        return id;
    }

    void replaceDestinationReference() {
        accounts.put(destination, new Account("B", UUID.randomUUID().toString(), "USD", owner));
    }

    void unlink(UUID id) {
        accounts.remove(id);
    }

    UUID aliasOf(UUID id) {
        UUID alias = UUID.randomUUID();
        accounts.put(alias, accounts.get(id));
        return alias;
    }

    void fail(LegType type, Failure failure) {
        failures.put(type, failure);
    }

    int calls(LegType type) {
        return calls.getOrDefault(type, 0);
    }

    BigDecimal balance(UUID id) {
        return balances.get(accounts.get(id));
    }

    @Override
    public Optional<Account> authorizedAccount(String subject, UUID linkedAccountId) {
        return owner.equals(subject) ? Optional.ofNullable(accounts.get(linkedAccountId)) : Optional.empty();
    }

    @Override
    public PreparedWrite prepare(Operation operation) {
        return () -> execute(operation);
    }

    synchronized ProviderResult execute(Operation operation) {
        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            throw new AssertionError("Provider called inside a database transaction");
        }
        calls.merge(operation.type(), 1, Integer::sum);
        if (receipts.containsKey(operation.reference())) {
            return receipts.get(operation.reference());
        }

        Failure failure = failures.get(operation.type());
        if (failure == Failure.TIMEOUT_BEFORE) {
            throw new ReplyUnavailableException("Request lost");
        }

        ProviderResult result = failure == Failure.REJECT ? ProviderResult.rejected("provider") : apply(operation);
        receipts.put(operation.reference(), result);
        if (failure == Failure.TIMEOUT_AFTER) {
            throw new ReplyUnavailableException("Response lost");
        }
        return result;
    }

    int lookups() {
        return lookups;
    }

    void delayEvidenceFor(int queries) {
        inconclusiveLookups = queries;
    }

    void onLookup(Runnable callback) {
        onLookup = callback;
    }

    void resolve(UUID reference, ProviderResult result) {
        receipts.put(reference, result);
    }

    @Override
    public ProviderResult lookup(Operation operation) {
        UUID reference = operation.reference();
        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            throw new AssertionError("Lookup inside a database transaction");
        }
        lookups++;
        ProviderResult result = lookups <= inconclusiveLookups
                ? ProviderResult.unknown()
                : receipts.getOrDefault(reference, ProviderResult.unknown());
        onLookup.run();
        return result;
    }

    private ProviderResult apply(Operation operation) {
        BigDecimal delta = operation.type() == LegType.DEBIT ? operation.amount().negate() : operation.amount();
        BigDecimal updated = balances.get(operation.account()).add(delta);
        if (updated.signum() < 0) {
            return ProviderResult.rejected("balance");
        }
        balances.put(operation.account(), updated);
        return ProviderResult.confirmed("receipt-" + operation.reference());
    }
}
