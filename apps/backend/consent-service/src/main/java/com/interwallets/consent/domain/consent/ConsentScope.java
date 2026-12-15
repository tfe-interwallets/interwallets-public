package com.interwallets.consent.domain.consent;

import com.fasterxml.jackson.annotation.JsonValue;
import java.util.Locale;
import java.util.Optional;

/** Scope of the consent granted by the user for a provider link (RF-49). */
public enum ConsentScope {
    READ,
    TRANSFER;

    /** {@code TRANSFER} implies {@code READ}: operating on an account needs to see it. */
    public boolean covers(ConsentScope required) {
        return this == TRANSFER || required == READ;
    }

    /** Wire value (P5 #16): the enum name, so the API contract stays {@code READ}/{@code TRANSFER}. */
    @JsonValue
    public String wireValue() {
        return name();
    }

    /** Case-insensitive parse; empty when the value is not a known scope. */
    public static Optional<ConsentScope> parse(String value) {
        if (value == null || value.isBlank()) {
            return Optional.empty();
        }
        try {
            return Optional.of(valueOf(value.trim().toUpperCase(Locale.ROOT)));
        } catch (IllegalArgumentException ex) {
            return Optional.empty();
        }
    }

    /** Like {@link #parse}, but an unknown value is an error (answered as 400). */
    public static ConsentScope require(String value) {
        return parse(value).orElseThrow(() -> new InvalidScopeException(value));
    }
}
