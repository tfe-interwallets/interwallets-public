package com.interwallets.simc.api;

/** Operation payload for contract C, amounts in minor units. */
public record SimCOperationRequest(long importeCentavos, String moneda, String referencia) {
}
