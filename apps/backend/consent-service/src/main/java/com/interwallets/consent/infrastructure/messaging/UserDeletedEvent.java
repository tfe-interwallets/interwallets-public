package com.interwallets.consent.infrastructure.messaging;

import java.time.Instant;
import java.util.UUID;

/** Payload of {@code user.events} (UserDeleted). Declared here to avoid a shared event module. */
public record UserDeletedEvent(UUID userId, Instant occurredAt) {
}
