package com.interwallets.consent.application.model;

import com.fasterxml.jackson.annotation.JsonValue;
import com.interwallets.consent.domain.link.ProviderLinkStatus;
import java.util.Locale;

/** Status of a provider as the user sees it: the link statuses plus "never linked". */
public enum LinkState {
    NOT_LINKED,
    LINKED,
    EXPIRED,
    REVOKED;

    public static LinkState of(ProviderLinkStatus status) {
        return switch (status) {
            case LINKED -> LINKED;
            case EXPIRED -> EXPIRED;
            case REVOKED -> REVOKED;
        };
    }

    /** Wire value (P5 #16): lowercase, so the API contract stays {@code not_linked}, {@code linked}, … */
    @JsonValue
    public String wireValue() {
        return name().toLowerCase(Locale.ROOT);
    }
}
