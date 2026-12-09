package com.interwallets.transfer.domain;

/** Lifecycle of a transfer order. */
public enum TransferStatus {
    CREATED,
    DEBITED,
    COMPLETED,
    PENDING_VERIFICATION,
    REJECTED,
    COMPENSATING
}
