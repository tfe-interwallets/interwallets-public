package com.interwallets.query.infrastructure.client;

import com.interwallets.query.application.CallContext;
import com.interwallets.query.application.ConsentAccounts;
import com.interwallets.query.application.DownstreamUnavailableException;
import com.interwallets.query.application.LinkedAccount;
import java.util.List;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * consent-service ({@code /internal/consent/accounts}) through the load-balanced {@code RestClient}: the accounts the
 * user may read now. Relays the user's Bearer token and the correlation id.
 *
 * <p>Integración 1 had a stub here ({@code linkedAccounts(UUID)} returning an empty list) that nothing called.</p>
 */
public class ConsentServiceClient implements ConsentAccounts {

    private static final ParameterizedTypeReference<List<LinkedAccount>> ACCOUNTS = new ParameterizedTypeReference<>() {
    };

    private final RestClient rest;

    public ConsentServiceClient(RestClient rest) {
        this.rest = rest;
    }

    @Override
    public List<LinkedAccount> activeAccounts(CallContext context) {
        try {
            List<LinkedAccount> accounts = rest.get()
                    .uri(builder -> builder.path("/internal/consent/accounts").queryParam("scope", "READ").build())
                    .headers(headers -> DownstreamHeaders.relay(headers, context))
                    .retrieve()
                    .body(ACCOUNTS);
            return accounts == null ? List.of() : accounts;
        } catch (RestClientException ex) {
            throw new DownstreamUnavailableException("consent-service did not list the accounts", ex);
        }
    }
}
