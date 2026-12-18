package com.interwallets.transfer.application;

/** Only these public reasons may leave the transfer service. */
public final class TransferValidationException extends IllegalArgumentException {
    public enum Reason {
        SAME_ACCOUNT, CURRENCY_MISMATCH, UNSUPPORTED_PROVIDER, BALANCE_UNAVAILABLE, INSUFFICIENT_FUNDS
    }

    private final Reason reason;

    public TransferValidationException(Reason reason) {
        super(reason.name());
        this.reason = reason;
    }

    public Reason reason() {
        return reason;
    }
}
