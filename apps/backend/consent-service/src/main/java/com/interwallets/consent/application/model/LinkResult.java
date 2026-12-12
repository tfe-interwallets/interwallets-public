package com.interwallets.consent.application.model;

/**
 * Outcome of linking a provider.
 *
 * @param state   status of the provider after the call
 * @param created {@code true} when the call created a new link; {@code false} when one already existed
 *                (repeated link, renewal of an expired one or scope upgrade)
 */
public record LinkResult(ProviderState state, boolean created) {
}
