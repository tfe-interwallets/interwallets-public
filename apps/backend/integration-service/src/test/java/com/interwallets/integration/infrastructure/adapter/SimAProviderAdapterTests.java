package com.interwallets.integration.infrastructure.adapter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withResourceNotFound;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServiceUnavailable;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.interwallets.common.model.Balance;
import com.interwallets.common.model.BalanceType;
import com.interwallets.common.model.Movement;
import com.interwallets.common.model.MovementDirection;
import com.interwallets.integration.domain.port.MalformedProviderResponse;
import com.interwallets.integration.domain.port.ProviderCredentialsException;
import com.interwallets.integration.domain.port.ProviderUnavailableException;
import com.interwallets.integration.domain.port.UnknownProviderAccountException;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.ExpectedCount;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class SimAProviderAdapterTests {

    private static final String BASE = "http://sim-a";

    private MockRestServiceServer server;
    private SimAProviderAdapter adapter;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder().baseUrl(BASE);
        server = MockRestServiceServer.bindTo(builder).build();
        adapter = new SimAProviderAdapter(builder.build());
    }

    @Test
    void mapsTheAvailableBalance() {
        server.expect(requestTo(BASE + "/accounts/A-0001/balance")).andRespond(json("""
                {"accountId":"A-0001","currency":"ARS","available":"1250.7500","updatedAt":"2026-02-01T10:15:00Z"}
                """));

        List<Balance> balances = adapter.balances("A-0001");

        assertThat(balances).containsExactly(new Balance(
                "A-0001", "sim-a", new BigDecimal("1250.7500"), "ARS", BalanceType.AVAILABLE,
                Instant.parse("2026-02-01T10:15:00Z")));
        server.verify();
    }

    @Test
    void readsEveryOffsetPageUntilAShortOne() {
        int size = SimAProviderAdapter.PAGE_SIZE;
        server.expect(requestTo(BASE + "/accounts/A-0001/movements?offset=0&limit=" + size))
                .andRespond(json(page(0, size)));
        server.expect(requestTo(BASE + "/accounts/A-0001/movements?offset=" + size + "&limit=" + size))
                .andRespond(json(page(size, 2)));

        List<Movement> movements = adapter.movements("A-0001", null, null);

        assertThat(movements).hasSize(size + 2);
        assertThat(movements.getFirst()).isEqualTo(new Movement(
                "A-MOV-0", "A-0001", new BigDecimal("10.5000"), "ARS", MovementDirection.DEBIT,
                Instant.parse("2026-01-20T12:30:00Z"), "Compra"));
        server.verify();
    }

    @Test
    void passesTheDateRange() {
        server.expect(requestTo(BASE
                        + "/accounts/A-0001/movements?offset=0&limit=50&from=2026-01-01T00:00:00Z&to=2026-02-01T00:00:00Z"))
                .andRespond(json(page(0, 0)));

        assertThat(adapter.movements(
                "A-0001", Instant.parse("2026-01-01T00:00:00Z"), Instant.parse("2026-02-01T00:00:00Z"))).isEmpty();
        server.verify();
    }

    @Test
    void rejectsAnInvalidCurrency() {
        server.expect(requestTo(BASE + "/accounts/A-0001/balance")).andRespond(json("""
                {"accountId":"A-0001","currency":"ars","available":"1.0000","updatedAt":"2026-02-01T10:15:00Z"}
                """));

        assertThatThrownBy(() -> adapter.balances("A-0001"))
                .isInstanceOf(MalformedProviderResponse.class)
                .hasMessageContaining("invalid currency");
    }

    @Test
    void rejectsAnAmountThatDoesNotParse() {
        server.expect(requestTo(BASE + "/accounts/A-0001/balance")).andRespond(json("""
                {"accountId":"A-0001","currency":"ARS","available":"mil","updatedAt":"2026-02-01T10:15:00Z"}
                """));

        assertThatThrownBy(() -> adapter.balances("A-0001")).isInstanceOf(MalformedProviderResponse.class);
    }

    @Test
    void rejectsAPageLargerThanRequested() {
        server.expect(ExpectedCount.once(), requestTo(BASE + "/accounts/A-0001/movements?offset=0&limit=50"))
                .andRespond(json(page(0, SimAProviderAdapter.PAGE_SIZE + 1)));

        assertThatThrownBy(() -> adapter.movements("A-0001", null, null))
                .isInstanceOf(MalformedProviderResponse.class)
                .hasMessageContaining("page of 51");
    }

    @Test
    void mapsAMissingAccountTo404AndAFailureToUnavailable() {
        server.expect(requestTo(BASE + "/accounts/A-9999/balance")).andRespond(withResourceNotFound());
        server.expect(requestTo(BASE + "/accounts/A-0001/balance")).andRespond(withServiceUnavailable());

        assertThatThrownBy(() -> adapter.balances("A-9999"))
                .isInstanceOf(UnknownProviderAccountException.class)
                .satisfies(ex -> assertThat(ex.getMessage()).doesNotContain("A-9999"));
        assertThatThrownBy(() -> adapter.balances("A-0001"))
                .isInstanceOf(ProviderUnavailableException.class)
                .extracting("code").isEqualTo("provider_error");
    }

    @Test
    void classifiesThrottlingTimeoutsAndRejectedCredentials() {
        server.expect(requestTo(BASE + "/accounts/A-0001/balance")).andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS));
        server.expect(requestTo(BASE + "/accounts/A-0001/balance")).andRespond(withStatus(HttpStatus.REQUEST_TIMEOUT));
        server.expect(requestTo(BASE + "/accounts/A-0001/balance")).andRespond(withStatus(HttpStatus.UNAUTHORIZED));

        assertThatThrownBy(() -> adapter.balances("A-0001"))
                .isInstanceOf(ProviderUnavailableException.class)
                .extracting("code").isEqualTo("provider_throttled");
        assertThatThrownBy(() -> adapter.balances("A-0001"))
                .isInstanceOf(ProviderUnavailableException.class)
                .extracting("code").isEqualTo("provider_timeout");
        assertThatThrownBy(() -> adapter.balances("A-0001"))
                .isInstanceOf(ProviderCredentialsException.class)
                .extracting("code").isEqualTo("provider_credentials_rejected");
    }

    @Test
    void anUnexpectedClientErrorIsAMalformedResponse() {
        server.expect(requestTo(BASE + "/accounts/A-0001/balance")).andRespond(withStatus(HttpStatus.BAD_REQUEST));

        assertThatThrownBy(() -> adapter.balances("A-0001"))
                .isInstanceOf(MalformedProviderResponse.class)
                .hasMessageContaining("unexpected status 400")
                .hasMessageNotContaining("A-0001");
    }

    @Test
    void rejectsMismatchedAccountWithoutLeakingAccountNumbers() {
        server.expect(requestTo(BASE + "/accounts/A-0001/balance")).andRespond(json("""
                {"accountId":"A-9999","currency":"ARS","available":"1.0000","updatedAt":"2026-02-01T10:15:00Z"}
                """));

        assertThatThrownBy(() -> adapter.balances("A-0001"))
                .isInstanceOf(MalformedProviderResponse.class)
                .hasMessageContaining("account mismatch")
                .satisfies(ex -> assertThat(ex.getMessage()).doesNotContain("A-0001").doesNotContain("A-9999"));
    }

    private static String page(int start, int count) {
        String items = IntStream.range(start, start + count)
                .mapToObj(index -> """
                        {"movementId":"A-MOV-%d","amount":"10.5000","currency":"ARS","direction":"DEBIT",
                         "occurredAt":"2026-01-20T12:30:00Z","description":"Compra"}""".formatted(index))
                .collect(Collectors.joining(","));
        return "{\"accountId\":\"A-0001\",\"items\":[" + items + "],\"page\":{}}";
    }

    private static org.springframework.test.web.client.ResponseCreator json(String body) {
        return withSuccess(body, MediaType.APPLICATION_JSON);
    }
}
