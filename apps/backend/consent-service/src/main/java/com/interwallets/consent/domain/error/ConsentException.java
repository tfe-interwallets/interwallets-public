package com.interwallets.consent.domain.error;

/**
 * Base of every expected error of consent-service. Each subclass fixes its {@link ConsentErrorCode}, and one
 * handler turns any of them into the answer: a new error needs a subclass and a code, not a new handler.
 */
public abstract class ConsentException extends RuntimeException {

    private final ConsentErrorCode code;

    protected ConsentException(ConsentErrorCode code, String message) {
        super(message);
        this.code = code;
    }

    public ConsentErrorCode code() {
        return code;
    }
}
