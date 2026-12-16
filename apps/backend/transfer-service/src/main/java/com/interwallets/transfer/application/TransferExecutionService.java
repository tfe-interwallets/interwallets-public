package com.interwallets.transfer.application;

import com.interwallets.transfer.application.TransferJournal.Claim;
import com.interwallets.transfer.application.port.TransferAccounts;
import com.interwallets.transfer.application.port.TransferAccounts.Account;
import com.interwallets.transfer.application.port.TransferProvider;
import com.interwallets.transfer.application.port.TransferProvider.Operation;
import com.interwallets.transfer.domain.LegType;
import com.interwallets.transfer.domain.ProviderResult;
import com.interwallets.transfer.domain.TransferOrder;
import com.interwallets.transfer.domain.TransferStatus;
import com.interwallets.transfer.infrastructure.persistence.TransferOrderRepository;
import java.util.Optional;
import java.util.UUID;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Wired only when account authorization and provider adapters are available. */
public class TransferExecutionService {

    private final TransferAccounts accounts;
    private final TransferProvider provider;
    private final TransferRegistrationService registration;
    private final TransferJournal journal;
    private final TransferOrderRepository orders;

    public TransferExecutionService(
            TransferAccounts accounts,
            TransferProvider provider,
            TransferRegistrationService registration,
            TransferJournal journal,
            TransferOrderRepository orders) {
        this.accounts = accounts;
        this.provider = provider;
        this.registration = registration;
        this.journal = journal;
        this.orders = orders;
    }

    @Transactional(propagation = Propagation.NEVER)
    public TransferOrder execute(RegisterTransfer command) {
        var replay = registration.existing(command);
        if (replay.isPresent()) {
            return replay.get().order();
        }

        Account source = resolve(command.userSub(), command.sourceAccountId(), command.currency());
        Account destination = resolve(command.userSub(), command.destinationAccountId(), command.currency());
        if (source.equals(destination)) {
            throw new IllegalArgumentException("Accounts resolve to the same provider account");
        }

        var registered = registration.register(command);
        if (!registered.created()) {
            return registered.order();
        }

        return advance(registered.order(), false);
    }

    @Transactional(propagation = Propagation.NEVER)
    public Optional<TransferOrder> check(String subject, UUID id) {
        return orders.findByIdAndUserSub(id, subject).map(order -> advance(order, true));
    }

    @Transactional(propagation = Propagation.NEVER)
    public void recover(UUID id) {
        orders.findById(id).ifPresent(order -> advance(order, false));
    }

    private TransferOrder advance(TransferOrder order, boolean manual) {
        UUID id = order.getId();
        while (true) {
            Optional<Claim> reservation = journal.reserve(id, manual);
            if (reservation.isEmpty()) {
                return orders.findById(id).orElseThrow();
            }

            Claim claim = reservation.get();
            ProviderResult result = perform(claim);
            Optional<TransferOrder> recorded = journal.record(claim, result, manual);
            if (recorded.isEmpty()) {
                return orders.findById(id).orElseThrow();
            }

            TransferOrder current = recorded.get();
            if (current.getStatus() != TransferStatus.DEBITED && current.getStatus() != TransferStatus.COMPENSATING) {
                return current;
            }
            // A confirmed result can authorize the next, previously unsent stage.
            manual = false;
        }
    }

    private ProviderResult perform(Claim claim) {
        TransferOrder order = claim.order();
        try {
            if (claim.lookup()) {
                return provider.lookup(claim.reference(), order.getCorrelationId());
            }

            UUID accountId = claim.type() == LegType.CREDIT ? order.getDestAccountId() : order.getSourceAccountId();
            Account account = resolve(order.getUserSub(), accountId, order.getCurrency());
            if (!journal.begin(claim)) {
                return ProviderResult.unknown();
            }
            return provider.execute(new Operation(claim.reference(), claim.type(), account,
                    order.getAmount(), order.getCorrelationId()));
        } catch (TransferProvider.ReplyUnavailableException ex) {
            return ProviderResult.unknown();
        }
    }

    private Account resolve(String subject, UUID id, String currency) {
        Account account = accounts.authorizedAccount(subject, id)
                .orElseThrow(TransferOperations.UnknownAccountException::new);
        if (!currency.equals(account.currency())) {
            throw new IllegalArgumentException("Currency mismatch");
        }
        return account;
    }
}
