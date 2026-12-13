package com.interwallets.query.infrastructure.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServiceUnavailable;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.interwallets.query.application.CallContext;
import com.interwallets.query.application.DownstreamUnavailableException;
import com.interwallets.query.application.LinkedAccount;
import java.io.IOException;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.ClientHttpRequestFactory;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

class ConsentServiceClientTests {

    private static final String BASE = "http://consent-service";
    private static final CallContext CONTEXT = new CallContext("jwt-123", "corr-456");

    private MockRestServiceServer server;
    private ConsentServiceClient client;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder().baseUrl(BASE);
        server = MockRestServiceServer.bindTo(builder).build();
        client = new ConsentServiceClient(builder.build());
    }

    @Test
    void deserializesLinkedAccountsAndRelaysHeaders() {
        server.expect(requestTo(BASE + "/internal/consent/accounts?scope=READ"))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer jwt-123"))
                .andExpect(header(DownstreamHeaders.CORRELATION_ID, "corr-456"))
                .andRespond(withSuccess("""
                        [
                          {
                            "id": "00000000-0000-4000-8000-00000000a001",
                            "externalAccountId": "A-0001",
                            "providerCode": "sim-a",
                            "providerName": "Simulador A",
                            "currency": "ARS",
                            "maskedRef": "****0001"
                          }
                        ]
                        """, MediaType.APPLICATION_JSON));

        List<LinkedAccount> accounts = client.activeAccounts(CONTEXT);

        assertThat(accounts).containsExactly(new LinkedAccount(
                "00000000-0000-4000-8000-00000000a001", "A-0001", "sim-a", "Simulador A", "ARS", "****0001"));
        server.verify();
    }

    @Test
    void propagates401And403InsteadOfTurningThemInto503() {
        server.expect(requestTo(BASE + "/internal/consent/accounts?scope=READ"))
                .andRespond(withStatus(HttpStatus.UNAUTHORIZED));
        server.expect(requestTo(BASE + "/internal/consent/accounts?scope=READ"))
                .andRespond(withStatus(HttpStatus.FORBIDDEN));

        assertThatThrownBy(() -> client.activeAccounts(CONTEXT))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(ex -> ((ResponseStatusException) ex).getStatusCode().value())
                .isEqualTo(401);
        assertThatThrownBy(() -> client.activeAccounts(CONTEXT))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(ex -> ((ResponseStatusException) ex).getStatusCode().value())
                .isEqualTo(403);
    }

    @Test
    void maps5xxAndTimeoutsToDownstreamUnavailable() {
        server.expect(requestTo(BASE + "/internal/consent/accounts?scope=READ"))
                .andRespond(withServiceUnavailable());

        assertThatThrownBy(() -> client.activeAccounts(CONTEXT))
                .isInstanceOf(DownstreamUnavailableException.class);

        ClientHttpRequestFactory failingFactory = (uri, method) -> {
            throw new IOException("connect timed out");
        };
        ConsentServiceClient timeoutClient = new ConsentServiceClient(
                RestClient.builder().baseUrl(BASE).requestFactory(failingFactory).build());

        assertThatThrownBy(() -> timeoutClient.activeAccounts(CONTEXT))
                .isInstanceOf(DownstreamUnavailableException.class);
    }

    @Test
    void doesNotMaskMalformedJsonAsServiceUnavailable() {
        server.expect(requestTo(BASE + "/internal/consent/accounts?scope=READ"))
                .andRespond(withSuccess("not-json", MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> client.activeAccounts(CONTEXT))
                .isInstanceOf(RestClientException.class)
                .isNotInstanceOf(DownstreamUnavailableException.class);
    }
}
