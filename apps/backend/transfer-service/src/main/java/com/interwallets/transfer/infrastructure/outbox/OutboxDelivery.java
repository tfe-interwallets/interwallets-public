package com.interwallets.transfer.infrastructure.outbox;

import java.time.Instant;
import java.util.UUID;

/** Immutable snapshot of one leased event. The token stays local and changes on every claim. */
record OutboxDelivery(
        UUID id,
        UUID orderId,
        long sequence,
        String type,
        Instant occurredAt,
        String payload,
        UUID token,
        int failures) {
}
