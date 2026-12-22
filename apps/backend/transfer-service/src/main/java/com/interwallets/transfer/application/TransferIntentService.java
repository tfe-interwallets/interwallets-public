package com.interwallets.transfer.application;

import com.interwallets.transfer.application.port.TransferAccounts;
import com.interwallets.transfer.application.port.TransferAccounts.Account;
import com.interwallets.transfer.application.port.TransferProvider;
import com.interwallets.transfer.domain.TransferIntent;
import com.interwallets.transfer.domain.TransferOrder;
import com.interwallets.transfer.infrastructure.persistence.TransferIntentRepository;
import com.interwallets.transfer.infrastructure.persistence.TransferOrderRepository;
import java.time.Clock;
import java.util.UUID;
import org.springframework.transaction.support.TransactionTemplate;

public class TransferIntentService {
    private final TransferAccounts accounts;
    private final TransferProvider provider;
    private final TransferRegistrationService registration;
    private final TransferExecutionService execution;
    private final TransferIntentRepository intents;
    private final TransactionTemplate transactions;
    private final Clock clock;
    private final TransferOrderRepository orders;

    public TransferIntentService(TransferAccounts accounts, TransferProvider provider,
            TransferRegistrationService registration, TransferExecutionService execution,
            TransferIntentRepository intents, TransactionTemplate transactions, Clock clock, TransferOrderRepository orders) {
        this.accounts = accounts;
        this.provider = provider;
        this.registration = registration;
        this.execution = execution;
        this.intents = intents;
        this.transactions = transactions;
        this.clock = clock;
        this.orders = orders;
    }

    public TransferIntent review(RegisterTransfer command) {
        var intent = validate(command, null, UUID.randomUUID());
        intents.save(intent);
        return intent;
    }

    public TransferIntent reviewResume(UUID orderId, String subject, UUID key) {
        var order = orders.findByIdAndUserSub(orderId, subject).orElseThrow(IdempotencyConflictException::new);
        return review(forOrder(order, key), orderId);
    }

    public TransferIntent review(RegisterTransfer command, UUID orderId) {
        var order = orders.findByIdAndUserSub(orderId, command.userSub())
                .orElseThrow(IdempotencyConflictException::new);
        if (!"RECONFIRM".equals(order.getNextAction())
                || !forOrder(order, command.idempotencyKey()).requestHash().equals(command.requestHash())) {
            throw new IdempotencyConflictException();
        }
        var intent = validate(command, order, UUID.randomUUID());
        intents.save(intent);
        return intent;
    }

    private RegisterTransfer forOrder(TransferOrder order, UUID key) {
        return new RegisterTransfer(order.getUserSub(), key, order.getSourceAccountId(), order.getDestAccountId(),
                order.getAmount().movePointRight(2).longValueExact(), order.getCurrency(), order.getCorrelationId());
    }

    public TransferOrder resume(UUID orderId, UUID intentId, String subject) {
        var order = orders.findByIdAndUserSub(orderId, subject).orElseThrow(IdempotencyConflictException::new);
        var intent = transactions.execute(status -> intents.lock(intentId, subject)
                .filter(value -> orderId.equals(value.resumeOrder())).orElseThrow(IdempotencyConflictException::new));
        if (orderId.equals(intent.consumedBy())) {
            return order;
        }
        var current = validate(forOrder(order, intent.key()), order, intentId);
        var result = transactions.execute(status -> {
            var locked = intents.lock(intentId, subject).orElseThrow(IdempotencyConflictException::new);
            var active = orders.lockOrder(orderId);
            if (orderId.equals(locked.consumedBy())) {
                return new TransferRegistrationService.Registration(active, false);
            }
            check(locked, current);
            if (!"RECONFIRM".equals(active.getNextAction())) {
                throw new IdempotencyConflictException();
            }
            active.reauthorize(clock.instant());
            intents.consume(intentId, orderId);
            return new TransferRegistrationService.Registration(active, true);
        });
        return result.created() ? execution.advance(result.order(), false) : result.order();
    }

    private TransferIntent validate(RegisterTransfer command, TransferOrder order, UUID intentId) {
        Account source = resolve(command, command.sourceAccountId(), order);
        Account destination = resolve(command, command.destinationAccountId(), order);
        boolean needsDebit = order == null || order.nextOperation() == com.interwallets.transfer.domain.LegType.DEBIT;
        if (source.equals(destination)) {
            throw new TransferValidationException(TransferValidationException.Reason.SAME_ACCOUNT);
        }
        if (needsDebit) {
            provider.validateTransfer(source, destination, command.amount());
        }
        return new TransferIntent(intentId, command.userSub(), command.idempotencyKey(),
                command.requestHash(), source.provider(), intents.fingerprint(intentId, "source", source.externalId()),
                destination.provider(),
                intents.fingerprint(intentId, "destination", destination.externalId()), command.currency(), command.cents(), clock.instant().plusSeconds(300),
                order == null ? null : order.getId(), null);
    }

    private Account resolve(RegisterTransfer command, UUID id, TransferOrder order) {
        var authorized = order == null
                ? accounts.authorizedAccount(command.userSub(), id)
                : accounts.verify(command.userSub(), id, order.getId());
        var account = authorized.orElseThrow(TransferOperations.UnknownAccountException::new);
        if (!command.currency().equals(account.currency())) {
            throw new TransferValidationException(TransferValidationException.Reason.CURRENCY_MISMATCH);
        }
        return account;
    }

    public TransferOrder confirm(UUID intentId, RegisterTransfer command) {
        var replay = registration.existing(command);
        if (replay.isPresent()) {
            return replay.get().order();
        }
        var current = validate(command, null, intentId);
        var result = transactions.execute(status -> {
            var locked = intents.lock(intentId, command.userSub());
            var winner = registration.existing(command);
            if (winner.isPresent()) {
                return winner.get();
            }
            check(locked.orElseThrow(IdempotencyConflictException::new), current);
            var registered = registration.register(command);
            if (registered.created()) {
                intents.consume(intentId, registered.order().getId());
            }
            return registered;
        });
        return result.created() ? execution.advance(result.order(), false) : result.order();
    }

    private void check(TransferIntent stored, TransferIntent current) {
        if (!java.util.Objects.equals(stored.resumeOrder(), current.resumeOrder())
                || stored.consumedBy() != null || !clock.instant().isBefore(stored.expiresAt())
                || !stored.key().equals(current.key()) || !stored.hash().equals(current.hash())
                || !stored.sourceProvider().equals(current.sourceProvider())
                || !stored.destinationProvider().equals(current.destinationProvider())
                || !stored.sourceRef().equals(current.sourceRef())
                || !stored.destinationRef().equals(current.destinationRef())) {
            throw new IdempotencyConflictException();
        }
    }
}
