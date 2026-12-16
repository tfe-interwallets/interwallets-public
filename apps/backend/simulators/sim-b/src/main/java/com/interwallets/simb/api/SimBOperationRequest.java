package com.interwallets.simb.api;

/** Operation payload for contract B, amounts in minor units. */
public record SimBOperationRequest(long amountMinor, String ccy, String ref, java.util.UUID originalDebit) {
}
