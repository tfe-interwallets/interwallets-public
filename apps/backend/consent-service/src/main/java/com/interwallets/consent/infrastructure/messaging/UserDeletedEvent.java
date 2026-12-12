package com.interwallets.consent.infrastructure.messaging;

import java.time.Instant;

/**
 * Payload of {@code user.events} (UserDeleted). Declared here to avoid a shared event module.
 *
 * @param sub        Keycloak {@code sub} claim of the deleted user, as text: the same identity that
 *                   {@code provider_link.user_sub} stores (an OIDC {@code sub} is not necessarily a UUID)
 * @param occurredAt when the user was deleted
 */
public record UserDeletedEvent(String sub, Instant occurredAt) {
}
