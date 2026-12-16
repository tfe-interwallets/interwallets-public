package com.interwallets.transfer.application;

import com.interwallets.transfer.domain.LegStatus;
import com.interwallets.transfer.domain.LegType;
import com.interwallets.transfer.domain.OutboxEvent;
import com.interwallets.transfer.domain.ProviderResult;
import com.interwallets.transfer.domain.TransferLeg;
import com.interwallets.transfer.domain.TransferOrder;
import com.interwallets.transfer.domain.TransferStatus;
import com.interwallets.transfer.infrastructure.persistence.OutboxEventRepository;
import com.interwallets.transfer.infrastructure.persistence.TransferLegRepository;
import com.interwallets.transfer.infrastructure.persistence.TransferOrderRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

/** Short local transactions on either side of a provider call. */
@Service
public class TransferJournal {

    private final TransferOrderRepository orders;
    private final TransferLegRepository legs;
    private final OutboxEventRepository outbox;
    private final VerificationPolicy policy;
    private final Clock clock;
    private final JsonMapper json;

    public TransferJournal(
            TransferOrderRepository orders,
            TransferLegRepository legs,
            OutboxEventRepository outbox,
            VerificationPolicy policy,
            Clock clock,
            JsonMapper json) {
        this.orders = orders;
        this.legs = legs;
        this.outbox = outbox;
        this.policy = policy;
        this.clock = clock;
        this.json = json;
    }

    /** A version fences off replies from a previous lease, even after a process restart. */
    public record Claim(TransferOrder order, LegType type, UUID reference, boolean lookup, long version) {
    }

    @Transactional
    public Optional<Claim> reserve(UUID id, boolean manual) {
        TransferOrder order = orders.lockOrder(id);
        Instant now = clock.instant();
        if (order != null && !order.getUpdatedAt().plusSeconds(1800).isAfter(now)
                && order.getNextCheckAt() != null) {
            org.slf4j.LoggerFactory.getLogger(TransferJournal.class)
                    .warn("Transfer unresolved for 30 minutes, order={}", id);
        }
        if (order == null || !order.reserve(now, now.plus(policy.lease()), manual)) {
            return Optional.empty();
        }
        TransferLeg leg = legs.findByOrderIdAndType(id, order.nextOperation()).orElseThrow();
        orders.flush();
        return Optional.of(new Claim(order, leg.getType(), leg.getId(),
                leg.getStatus() != LegStatus.PENDING, order.getVersion()));
    }

    @Transactional(readOnly = true)
    public UUID debitReference(UUID orderId) {
        return legs.findByOrderId(orderId).stream().filter(leg -> leg.getType() == LegType.DEBIT)
                .findFirst().orElseThrow().getId();
    }

    @Transactional
    public void suspend(Claim claim, String action) {
        var order = orders.lockOrder(claim.order().getId());
        var now = clock.instant();
        if (!order.ownsReservation(claim.version(), now)) {
            return;
        }
        suspend(order, claim, action);
    }

    private void suspend(TransferOrder order, Claim claim, String action) {
        Instant now = clock.instant();
        if (!action.equals(order.getNextAction())) {
            String event = action.equals("RENEW") ? "TransferPermissionRequired" : "TransferReconfirmationRequired";
            var payload = new EventPayload(order.getId(), order.getCorrelationId(), claim.reference(), order.getStatus());
            outbox.save(OutboxEvent.of(order.getId(), event, outbox.lastSequence(order.getId()) + 1,
                    now, json.writeValueAsString(payload)));
        }
        order.suspend(action, now.plus(policy.delay(order.getCheckAttempts())));
    }

    @Transactional
    public void deferUnsent(Claim claim) {
        var order = orders.lockOrder(claim.order().getId());
        var now = clock.instant();
        if (!claim.lookup() && order.ownsReservation(claim.version(), now)) {
            order.defer(now.plus(policy.delay(order.getCheckAttempts())), false);
        }
    }

    @Transactional
    public void requireReconfirmation(Claim claim) {
        var order = orders.lockOrder(claim.order().getId());
        if (claim.lookup() || claim.type() != LegType.DEBIT || !order.ownsReservation(claim.version(), clock.instant())) {
            return;
        }
        legs.findByOrderIdAndType(order.getId(), LegType.DEBIT).orElseThrow().cancelUnsentDebit();
        suspend(order, claim, "RECONFIRM");
    }

    /** Commit the attempt before dispatch so a lost reply can only trigger a lookup. */
    @Transactional
    public boolean begin(Claim claim) {
        TransferOrder order = orders.lockOrder(claim.order().getId());
        if (!order.ownsReservation(claim.version(), clock.instant())) {
            return false;
        }
        legs.findByOrderIdAndType(order.getId(), claim.type()).orElseThrow().beginAttempt();
        return true;
    }

    /** Persist the transition and its events together, ignoring responses from expired workers. */
    @Transactional
    public Optional<TransferOrder> record(Claim claim, ProviderResult result, boolean manual) {
        UUID orderId = claim.order().getId();
        TransferOrder order = orders.lockOrder(orderId);
        Instant now = clock.instant();
        if (!order.ownsReservation(claim.version(), now)) {
            return Optional.empty();
        }

        boolean unresolved = result.status() == LegStatus.UNKNOWN
                || (claim.type() == LegType.COMPENSATION && result.status() == LegStatus.FAILED);
        if (unresolved && order.getStatus() == TransferStatus.PENDING_VERIFICATION) {
            order.clearAction();
            order.defer(now.plus(policy.delay(order.getCheckAttempts())), manual);
            return Optional.of(order);
        }

        TransferLeg leg = legs.findByOrderIdAndType(orderId, claim.type()).orElseThrow();
        order.apply(leg, result, now);
        if (order.getStatus() == TransferStatus.PENDING_VERIFICATION) {
            order.defer(now.plus(policy.initialDelay()), false);
        }
        if (order.getStatus() == TransferStatus.COMPENSATING) {
            legs.save(TransferLeg.pending(orderId, LegType.COMPENSATION));
        }

        long sequence = outbox.lastSequence(orderId);
        EventPayload payload = new EventPayload(orderId, order.getCorrelationId(), leg.getId(), order.getStatus());
        String body = json.writeValueAsString(payload);
        for (String event : events(order.getStatus(), leg.getType())) {
            outbox.save(OutboxEvent.of(orderId, event, ++sequence, now, body));
        }
        return Optional.of(order);
    }

    private static List<String> events(TransferStatus status, LegType type) {
        return switch (status) {
            case DEBITED -> List.of("TransferDebited");
            case COMPLETED -> List.of("TransferCompleted");
            case PENDING_VERIFICATION -> List.of("TransferPendingVerification");
            case COMPENSATING -> List.of("TransferCompensationStarted");
            case REJECTED -> type == LegType.COMPENSATION
                    ? List.of("TransferCompensated", "TransferRejected")
                    : List.of("TransferRejected");
            case CREATED -> throw new IllegalStateException("Missing state transition");
        };
    }

    private record EventPayload(UUID orderId, UUID correlationId, UUID reference, TransferStatus status) {
    }
}
