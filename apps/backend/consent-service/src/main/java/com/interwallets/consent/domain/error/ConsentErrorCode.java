package com.interwallets.consent.domain.error;

import java.util.Locale;

/**
 * Every error that consent-service answers: the error contract of the service in one place.
 *
 * <p>Each code says what kind of failure it is, not which HTTP status it gets: the API layer maps the kind to a
 * status, so the domain does not depend on HTTP. The slug ({@code link_not_found}…) is what clients see in the
 * {@code type} and {@code title} of the answer; renaming a constant changes the contract.</p>
 */
public enum ConsentErrorCode {

    PROVIDER_NOT_FOUND(Kind.NOT_FOUND),
    LINK_NOT_FOUND(Kind.NOT_FOUND),
    LINK_TRANSITION_NOT_ALLOWED(Kind.CONFLICT),
    CONCURRENT_MODIFICATION(Kind.CONFLICT),
    INVALID_SCOPE(Kind.INVALID_INPUT);

    /** What went wrong, independent of the transport. */
    public enum Kind {
        NOT_FOUND,
        CONFLICT,
        INVALID_INPUT
    }

    private final Kind kind;

    ConsentErrorCode(Kind kind) {
        this.kind = kind;
    }

    public Kind kind() {
        return kind;
    }

    /** Stable code for clients, for example {@code link_not_found}. */
    public String slug() {
        return name().toLowerCase(Locale.ROOT);
    }
}
