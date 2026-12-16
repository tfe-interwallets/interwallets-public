package com.interwallets.transfer.application;

import com.interwallets.transfer.domain.IdempotencyKey;
import com.interwallets.transfer.domain.IdempotencyRecord;
import com.interwallets.transfer.domain.LegType;
import com.interwallets.transfer.domain.OutboxEvent;
import com.interwallets.transfer.domain.TransferLeg;
import com.interwallets.transfer.domain.TransferOrder;
import com.interwallets.transfer.infrastructure.persistence.IdempotencyRecordRepository;
import com.interwallets.transfer.infrastructure.persistence.OutboxEventRepository;
import com.interwallets.transfer.infrastructure.persistence.TransferLegRepository;
import com.interwallets.transfer.infrastructure.persistence.TransferOrderRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

/** Registers the local intent only. Provider calls must happen after this transaction commits. */
@Service
public class TransferRegistrationService {

    private final IdempotencyRecordRepository keys;
    private final TransferOrderRepository orders;
    private final TransferLegRepository legs;
    private final OutboxEventRepository outbox;
    private final JsonMapper json;
    private final Clock clock;

    public TransferRegistrationService(
            IdempotencyRecordRepository keys,
            TransferOrderRepository orders,
            TransferLegRepository legs,
            OutboxEventRepository outbox,
            JsonMapper json,
            Clock clock) {
        this.keys = keys;
        this.orders = orders;
        this.legs = legs;
        this.outbox = outbox;
        this.json = json;
        this.clock = clock;
    }

    public record Registration(TransferOrder order, boolean created) {
    }

    /** A retry reads the caller's original order without authorizing another payment. */
    @Transactional(readOnly = true)
    public Optional<Registration> existing(RegisterTransfer command) {
        return findExisting(command);
    }

    private Optional<Registration> findExisting(RegisterTransfer command) {
        var key = new IdempotencyKey(command.userSub(), command.idempotencyKey().toString());
        return keys.findById(key).map(record -> replay(record, command));
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Registration register(RegisterTransfer command) {
        UUID orderId = UUID.randomUUID();
        String key = command.idempotencyKey().toString();
        String hash = command.requestHash();

        if (keys.claim(command.userSub(), key, hash, orderId) == 0) {
            // READ COMMITTED sees the winner in a new statement after ON CONFLICT waits.
            return findExisting(command).orElseThrow();
        }

        Instant now = clock.instant();
        TransferOrder order = orders.save(TransferOrder.create(
                orderId, command.userSub(), command.sourceAccountId(), command.destinationAccountId(),
                command.amount(), command.currency(), command.correlationId(), now));

        legs.saveAll(List.of(
                TransferLeg.pending(orderId, LegType.DEBIT),
                TransferLeg.pending(orderId, LegType.CREDIT)));

        CreatedPayload payload = new CreatedPayload(orderId, command.correlationId(), order.getStatus().name());
        outbox.save(OutboxEvent.transferCreated(orderId, now, json.writeValueAsString(payload)));
        return new Registration(order, true);
    }

    private Registration replay(IdempotencyRecord existing, RegisterTransfer command) {
        if (!existing.getRequestHash().equals(command.requestHash())) {
            throw new IdempotencyConflictException();
        }

        TransferOrder order = orders.findByIdAndUserSub(existing.getOrderId(), command.userSub()).orElseThrow();
        return new Registration(order, false);
    }

    private record CreatedPayload(UUID orderId, UUID correlationId, String status) {
    }
}
