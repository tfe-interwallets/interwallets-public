package com.interwallets.query.infrastructure.client;

import com.interwallets.common.model.Balance;
import com.interwallets.common.model.Movement;
import com.interwallets.query.application.CallContext;
import com.interwallets.query.application.ProviderReads;
import java.util.List;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.web.client.RestClient;

/**
 * integration-service ({@code /internal/integration/providers/{code}/accounts/{id}/...}) through the load-balanced
 * {@code RestClient}. Any failure (404, 502, 503, timeout) propagates: the read model marks the provider unavailable.
 */
public class IntegrationServiceClient implements ProviderReads {

    private static final String ACCOUNT = "/internal/integration/providers/{code}/accounts/{accountId}";
    private static final ParameterizedTypeReference<List<Balance>> BALANCES = new ParameterizedTypeReference<>() {
    };
    private static final ParameterizedTypeReference<List<Movement>> MOVEMENTS = new ParameterizedTypeReference<>() {
    };

    private final RestClient rest;

    public IntegrationServiceClient(RestClient rest) {
        this.rest = rest;
    }

    @Override
    public List<Balance> balances(CallContext context, String providerCode, String externalAccountId) {
        List<Balance> balances = rest.get()
                .uri(ACCOUNT + "/balances", providerCode, externalAccountId)
                .headers(headers -> DownstreamHeaders.relay(headers, context))
                .retrieve()
                .body(BALANCES);
        return balances == null ? List.of() : balances;
    }

    @Override
    public List<Movement> movements(CallContext context, String providerCode, String externalAccountId) {
        List<Movement> movements = rest.get()
                .uri(ACCOUNT + "/movements", providerCode, externalAccountId)
                .headers(headers -> DownstreamHeaders.relay(headers, context))
                .retrieve()
                .body(MOVEMENTS);
        return movements == null ? List.of() : movements;
    }
}
