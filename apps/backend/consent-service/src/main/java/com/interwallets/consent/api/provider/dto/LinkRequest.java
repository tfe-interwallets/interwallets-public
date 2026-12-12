package com.interwallets.consent.api.provider.dto;

/** Body of {@code POST /api/consent/providers/{id}/link}. Optional; {@code scope} defaults to {@code READ}. */
public record LinkRequest(String scope) {
}
