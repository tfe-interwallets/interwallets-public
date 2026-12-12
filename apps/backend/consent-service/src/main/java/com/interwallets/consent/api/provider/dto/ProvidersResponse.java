package com.interwallets.consent.api.provider.dto;

import java.util.List;

/**
 * Body of {@code GET /api/consent/providers}.
 *
 * @param unavailable providers that could not be read. Always empty here: the catalog is local. It is kept so
 *                    the contract does not change when the accounts come from integration-service.
 */
public record ProvidersResponse(List<ProviderView> providers, List<String> unavailable) {
}
