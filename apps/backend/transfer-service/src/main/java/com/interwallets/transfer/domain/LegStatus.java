package com.interwallets.transfer.domain;

/** Confirmation status of a transfer leg against the provider. */
public enum LegStatus {
    PENDING,
    CONFIRMED,
    FAILED,
    UNKNOWN
}
