package com.interwallets.consent.application.model;

/**
 * A provider that can be linked.
 *
 * @param code provider code shared with integration-service ({@code sim-a}, {@code sim-b}, {@code sim-c})
 * @param name name shown to the user
 */
public record ProviderInfo(String code, String name, boolean supportsTransfers) {
}
