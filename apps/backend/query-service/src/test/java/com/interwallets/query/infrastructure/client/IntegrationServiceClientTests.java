package com.interwallets.query.infrastructure.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withResourceNotFound;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServiceUnavailable;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.interwallets.common.model.Balance;
import com.interwallets.common.model.BalanceType;
import com.interwallets.common.model.Movement;
import com.interwallets.common.model.MovementDirection;
import com.interwallets.query.application.CallContext;
import com.interwallets.query.application.ProviderReadException;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.Instant;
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

class IntegrationServiceClientTests {

    private static final String BASE = "http://integration-service";
    private static final CallContext CONTEXT = new CallContext("jwt-123", "corr-789");

    private MockRestServiceServer server;
    private IntegrationServiceClient client;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder().baseUrl(BASE);
        server = MockRestServiceServer.bindTo(builder).build();
        client = new IntegrationServiceClient(builder.build());
    }

    @Test
    void deserializesBalancesAndMovementsWithJacksonAndRelaysHeaders() {
        server.expect(requestTo(BASE + "/internal/integration/providers/sim-a/accounts/A-0001/balances"))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer jwt-123"))
                .andExpect(header(CallContext.CORRELATION_ID, "corr-789"))
                .andRespond(withSuccess("""
                        [
                          {
                            "externalAccountId": "A-0001",
                            "providerCode": "sim-a",
                            "amount": 1250.7500,
                            "currency": "ARS",
                            "type": "AVAILABLE",
                            "updatedAt": "2026-12-12T10:00:00Z"
                          }
                        ]
                        """, MediaType.APPLICATION_JSON));
        server.expect(requestTo(BASE + "/internal/integration/providers/sim-b/accounts/B10001/movements"))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer jwt-123"))
                .andExpect(header(CallContext.CORRELATION_ID, "corr-789"))
                .andRespond(withSuccess("""
                        [
                          {
                            "externalMovementId": "B-TXN-0002",
                            "externalAccountId": "B10001",
                            "amount": 520.00,
                            "currency": "USD",
                            "direction": "DEBIT",
                            "occurredAt": "2026-12-11T15:30:00Z",
                            "description": "groceries"
                          }
                        ]
                        """, MediaType.APPLICATION_JSON));

        List<Balance> balances = client.balances(CONTEXT, "sim-a", "A-0001");
        List<Movement> movements = client.movements(CONTEXT, "sim-b", "B10001", null, null);

        assertThat(balances).containsExactly(new Balance(
                "A-0001", "sim-a", new BigDecimal("1250.7500"), "ARS", BalanceType.AVAILABLE,
                Instant.parse("2026-12-12T10:00:00Z")));
        assertThat(movements).containsExactly(new Movement(
                "B-TXN-0002", "B10001", new BigDecimal("520.00"), "USD", MovementDirection.DEBIT,
                Instant.parse("2026-12-11T15:30:00Z"), "groceries"));
        server.verify();
    }

    @Test
    void onlyRecognizesAnExplicitCircuitRejectionOn503() {
        String url = BASE + "/internal/integration/providers/sim-b/accounts/B10001/balances";
        String body = """
                {"type":"urn:interwallets:integration:circuit_open","status":503}
                """;
        server.expect(requestTo(url)).andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON).body(body));
        server.expect(requestTo(url)).andRespond(withStatus(HttpStatus.BAD_GATEWAY)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON).body(body));
        server.expect(requestTo(url)).andRespond(withServiceUnavailable());
        assertThatThrownBy(() -> client.balances(CONTEXT, "sim-b", "B10001"))
                .isExactlyInstanceOf(ProviderReadException.CircuitOpen.class);
        for (int i = 0; i < 2; i++) {
            assertThatThrownBy(() -> client.balances(CONTEXT, "sim-b", "B10001"))
                    .isExactlyInstanceOf(ProviderReadException.class);
        }
        server.verify();
    }

    @Test
    void distinguishesIncompleteBalancesFromGenericBadGateway() {
        server.expect(requestTo(BASE + "/internal/integration/providers/sim-b/accounts/B10001/balances"))
                .andRespond(withStatus(HttpStatus.BAD_GATEWAY).contentType(MediaType.APPLICATION_PROBLEM_JSON)
                        .body("""
                                {"type":"urn:interwallets:integration:incomplete_response","status":502}
                                """));
        assertThat(client.balances(CONTEXT, "sim-b", "B10001")).isEmpty();
        server.verify();
    }

    @Test
    void mapsDownstreamHttpAndTransportFailuresToProviderReadExceptionWithoutAccountId() {
        server.expect(requestTo(BASE + "/internal/integration/providers/sim-a/accounts/A-0001/balances"))
                .andRespond(withResourceNotFound());
        server.expect(requestTo(BASE + "/internal/integration/providers/sim-a/accounts/A-0001/balances"))
                .andRespond(withStatus(HttpStatus.BAD_GATEWAY));
        server.expect(requestTo(BASE + "/internal/integration/providers/sim-a/accounts/A-0001/movements"))
                .andRespond(withServiceUnavailable());

        assertThatThrownBy(() -> client.balances(CONTEXT, "sim-a", "A-0001"))
                .isInstanceOf(ProviderReadException.class)
                .satisfies(ex -> assertThat(ex.getMessage()).doesNotContain("A-0001"));
        assertThatThrownBy(() -> client.balances(CONTEXT, "sim-a", "A-0001"))
                .isInstanceOf(ProviderReadException.class)
                .satisfies(ex -> assertThat(ex.getMessage()).doesNotContain("A-0001"));
        assertThatThrownBy(() -> client.movements(CONTEXT, "sim-a", "A-0001", null, null))
                .isInstanceOf(ProviderReadException.class)
                .satisfies(ex -> assertThat(ex.getMessage()).doesNotContain("A-0001"));

        ClientHttpRequestFactory failingFactory = (uri, method) -> {
            throw new IOException("read timed out");
        };
        IntegrationServiceClient timeoutClient = new IntegrationServiceClient(
                RestClient.builder().baseUrl(BASE).requestFactory(failingFactory).build());

        assertThatThrownBy(() -> timeoutClient.balances(CONTEXT, "sim-a", "A-0001"))
                .isInstanceOf(ProviderReadException.class)
                .satisfies(ex -> assertThat(ex.getMessage()).doesNotContain("A-0001"));
    }

    @Test
    void relaysTheDateRangeAsQueryParameters() {
        server.expect(requestTo(BASE
                        + "/internal/integration/providers/sim-b/accounts/B10001/movements"
                        + "?from=2026-12-01T00:00:00Z&to=2026-12-07T23:59:59Z"))
                .andRespond(withSuccess("[]", MediaType.APPLICATION_JSON));

        List<Movement> movements = client.movements(
                CONTEXT,
                "sim-b",
                "B10001",
                Instant.parse("2026-12-01T00:00:00Z"),
                Instant.parse("2026-12-07T23:59:59Z"));

        assertThat(movements).isEmpty();
        server.verify();
    }

    @Test
    void propagates401And403AndDoesNotWrapDeserializationErrors() {
        server.expect(requestTo(BASE + "/internal/integration/providers/sim-a/accounts/A-0001/balances"))
                .andRespond(withStatus(HttpStatus.UNAUTHORIZED));
        server.expect(requestTo(BASE + "/internal/integration/providers/sim-a/accounts/A-0001/movements"))
                .andRespond(withStatus(HttpStatus.FORBIDDEN));
        server.expect(requestTo(BASE + "/internal/integration/providers/sim-a/accounts/A-0001/balances"))
                .andRespond(withSuccess("{\"broken\":true}", MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> client.balances(CONTEXT, "sim-a", "A-0001"))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(ex -> ((ResponseStatusException) ex).getStatusCode().value())
                .isEqualTo(401);
        assertThatThrownBy(() -> client.movements(CONTEXT, "sim-a", "A-0001", null, null))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(ex -> ((ResponseStatusException) ex).getStatusCode().value())
                .isEqualTo(403);
        assertThatThrownBy(() -> client.balances(CONTEXT, "sim-a", "A-0001"))
                .isInstanceOf(RestClientException.class)
                .isNotInstanceOf(ProviderReadException.class);
    }
}
