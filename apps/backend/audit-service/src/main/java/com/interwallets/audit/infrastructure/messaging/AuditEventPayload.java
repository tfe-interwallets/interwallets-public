package com.interwallets.audit.infrastructure.messaging;

import java.time.Instant;
import java.util.UUID;

/** Payload expected on {@code audit.events}. */
public record AuditEventPayload(
        Instant occurredAt,
        String traceId,
        UUID userId,
        String action,
        String resourceRef,
        String outcome,
        UUID eventId,
        String actorSub) {
    public AuditEventPayload(Instant occurredAt, String traceId, UUID userId, String action,
            String resourceRef, String outcome) {
        this(occurredAt, traceId, userId, action, resourceRef, outcome, null, null);
    }
}
