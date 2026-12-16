package com.interwallets.transfer.application;

/** The same subject already used this key for different transfer details. */
public class IdempotencyConflictException extends RuntimeException {

    public IdempotencyConflictException() {
        super("Idempotency key already used for a different transfer");
    }
}
