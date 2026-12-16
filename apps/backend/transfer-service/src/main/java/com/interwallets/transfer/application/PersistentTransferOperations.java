package com.interwallets.transfer.application;

import com.interwallets.transfer.api.TransferResponses.TransferDraft;
import com.interwallets.transfer.api.TransferResponses.TransferResult;
import com.interwallets.transfer.api.TransferResponses.TransferSnapshot;
import com.interwallets.transfer.application.port.TransferAccounts;
import com.interwallets.transfer.infrastructure.client.ConsentAccounts;
import com.interwallets.transfer.infrastructure.persistence.TransferIntentRepository;
import com.interwallets.transfer.infrastructure.persistence.TransferOrderRepository;
import com.interwallets.transfer.security.TransferAssurance;
import com.interwallets.transfer.infrastructure.client.ServiceIdentity;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public class PersistentTransferOperations {
    private final TransferAssurance assurance;
    private final Clock clock;
    private final TransferAccounts accounts;
    private final TransferIntentService intents;
    private final TransferOrderRepository orders;
    private final TransferIntentRepository repository;
    private final Optional<ConsentAccounts> catalog;

    public PersistentTransferOperations(TransferAccounts accounts, TransferIntentService intents,
            TransferOrderRepository orders, TransferIntentRepository repository, Optional<ConsentAccounts> catalog,
            TransferAssurance assurance, Clock clock) {
        this.assurance = assurance;
        this.clock = clock;
        this.accounts = accounts;
        this.intents = intents;
        this.orders = orders;
        this.repository = repository;
        this.catalog = catalog;
    }

    public record AccountView(UUID id, String providerCode, String maskedRef, String currency) {
    }

    public record Review(UUID intentId, Instant expiresAt, String account, String destination,
            long cents, String currency, UUID orderId) {
    }

    public List<AccountView> catalog(String subject) {
        return catalog.orElseThrow().list(subject).stream()
                .map(link -> new AccountView(link.id(), link.providerCode(), link.maskedRef(), link.currency()))
                .toList();
    }

    public TransferSnapshot snapshot(String subject) {
        var history = orders.findByUserSubOrderByCreatedAtDescIdDesc(subject).stream()
                .map(TransferStatusReader::toView).toList();
        return new TransferSnapshot(Map.of(), history);
    }

    public Review review(String subject, UUID key, TransferDraft draft) {
        String currency = draft.orderId() == null
                ? accounts.authorizedAccount(subject, UUID.fromString(draft.account()))
                        .orElseThrow(TransferOperations.UnknownAccountException::new).currency()
                : orders.findByIdAndUserSub(draft.orderId(), subject)
                        .orElseThrow(IdempotencyConflictException::new).getCurrency();
        var command = command(subject, key, draft, currency);
        var intent = draft.orderId() == null ? intents.review(command) : intents.review(command, draft.orderId());
        return new Review(intent.id(), intent.expiresAt(), draft.account(), draft.destination(),
                draft.cents(), currency, draft.orderId());
    }

    public TransferResult send(String subject, UUID key, UUID intentId, UUID orderId, TransferDraft draft) {
        assurance.requireRecent(ServiceIdentity.user(), clock.instant());
        if (intentId == null) {
            throw new IllegalArgumentException("Missing intent");
        }
        var intent = repository.find(intentId, subject).orElseThrow(IdempotencyConflictException::new);
        var command = command(subject, key, draft, intent.currency());
        if (!intent.key().equals(key) || !intent.hash().equals(command.requestHash())
                || !java.util.Objects.equals(orderId, intent.resumeOrder())) {
            throw new IdempotencyConflictException();
        }
        var order = orderId == null ? intents.confirm(intentId, command) : intents.resume(orderId, intentId, subject);
        return new TransferResult(snapshot(subject), TransferStatusReader.toView(order));
    }

    private RegisterTransfer command(String subject, UUID key, TransferDraft draft, String currency) {
        return new RegisterTransfer(subject, key, UUID.fromString(draft.account()), UUID.fromString(draft.destination()),
                draft.cents(), currency, UUID.randomUUID());
    }
}
