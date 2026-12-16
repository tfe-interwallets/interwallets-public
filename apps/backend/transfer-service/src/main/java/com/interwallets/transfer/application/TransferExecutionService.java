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

    private final RecoveryAuthorization authorization;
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
        this.authorization = new RecoveryAuthorization(accounts);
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
        return orders.findByIdAndUserSub(id, subject).map(order -> advance(order, true, false));
    }

    @Transactional(propagation = Propagation.NEVER)
    public void recover(UUID id) {
        orders.findById(id).ifPresent(order -> advance(order, false, false));
    }

    TransferOrder advance(TransferOrder order, boolean manual) {
        return advance(order, manual, true);
    }

    private TransferOrder advance(TransferOrder order, boolean manual, boolean justAuthorized) {
        UUID id = order.getId();
        while (true) {
            Optional<Claim> reservation = journal.reserve(id, manual);
            if (reservation.isEmpty()) {
                return orders.findById(id).orElseThrow();
            }

            Claim claim = reservation.get();
            var permission = authorization.decide(claim.order(), claim.type(), claim.lookup());
            if (!justAuthorized && !claim.lookup() && claim.type() == LegType.DEBIT
                    && permission.decision() == RecoveryAuthorization.Decision.ALLOW) {
                journal.suspend(claim, "RECONFIRM");
                return orders.findById(id).orElseThrow();
            }
            if (permission.decision() != RecoveryAuthorization.Decision.ALLOW) {
                journal.suspend(claim, permission.decision() == RecoveryAuthorization.Decision.RECONFIRM
                        ? "RECONFIRM" : "RENEW");
                return orders.findById(id).orElseThrow();
            }
            ProviderResult result;
            try {
                result = perform(claim, permission.account());
            } catch (TransferProvider.PreparationUnavailableException ex) {
                journal.deferUnsent(claim);
                return orders.findById(id).orElseThrow();
            } catch (TransferProvider.ReconfirmationRequiredException ex) {
                journal.requireReconfirmation(claim);
                return orders.findById(id).orElseThrow();
            }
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

    private ProviderResult perform(Claim claim, Account account) {
        TransferOrder order = claim.order();
        try {
            UUID debit = claim.type() == LegType.COMPENSATION ? journal.debitReference(order.getId()) : null;
            var operation = new Operation(claim.reference(), claim.type(), account, order.getAmount(),
                    order.getCorrelationId(), order.getId(), debit);
            if (claim.lookup()) {
                return provider.lookup(operation);
            }
            var write = provider.prepare(operation);
            return journal.begin(claim) ? write.dispatch() : ProviderResult.unknown();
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
