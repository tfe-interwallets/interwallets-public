package com.interwallets.sima.api;

import java.math.BigDecimal;

/** Operation payload for contract A. */
public record SimAOperationRequest(BigDecimal amount, String currency, String reference, java.util.UUID originalDebit) {
}
