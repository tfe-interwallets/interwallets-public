package com.interwallets.integration.infrastructure.adapter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.interwallets.common.model.Balance;
import com.interwallets.common.model.BalanceType;
import com.interwallets.common.model.Movement;
import com.interwallets.common.model.MovementDirection;
import com.interwallets.integration.domain.port.MalformedProviderResponse;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.client.ResponseCreator;
import org.springframework.web.client.RestClient;

class SimBProviderAdapterTests {

    private static final String BASE = "http://sim-b";

    private MockRestServiceServer server;
    private SimBProviderAdapter adapter;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder().baseUrl(BASE);
        server = MockRestServiceServer.bindTo(builder).build();
        adapter = new SimBProviderAdapter(builder.build());
    }

    @Test
    void mapsTheLedgerBalanceFromMinorUnits() {
        server.expect(requestTo(BASE + "/v1/wallets/B10001/balance")).andRespond(json("""
                {"acct":"B10001","ledger_minor":987654,"ccy":"USD","as_of":1767225600000,"balance_type":"LEDGER"}
                """));

        List<Balance> balances = adapter.balances("B10001");

        assertThat(balances).containsExactly(new Balance(
                "B10001", "sim-b", new BigDecimal("9876.54"), "USD", BalanceType.LEDGER,
                Instant.ofEpochMilli(1767225600000L)));
    }

    @Test
    void followsTheCursorAndFiltersTheDateRange() {
        server.expect(requestTo(BASE + "/v1/wallets/B10001/movements?limit=50")).andRespond(json("""
                {"acct":"B10001","next_cursor":"B-TXN-0001","results":[
                  {"txn":"B-TXN-0001","amt_minor":250000,"ccy":"USD","kind":"C","posted_ms":1767000000000,"memo":"payroll"}]}
                """));
        server.expect(requestTo(BASE + "/v1/wallets/B10001/movements?limit=50&cursor=B-TXN-0001")).andRespond(json("""
                {"acct":"B10001","next_cursor":null,"results":[
                  {"txn":"B-TXN-0002","amt_minor":52000,"ccy":"USD","kind":"D","posted_ms":1767100000000,"memo":"groceries"}]}
                """));

        List<Movement> movements = adapter.movements("B10001", Instant.ofEpochMilli(1767050000000L), null);

        assertThat(movements).containsExactly(new Movement(
                "B-TXN-0002", "B10001", new BigDecimal("520.00"), "USD", MovementDirection.DEBIT,
                Instant.ofEpochMilli(1767100000000L), "groceries"));
        server.verify();
    }

    @Test
    void rejectsARepeatedCursor() {
        String page = """
                {"acct":"B10001","next_cursor":"same","results":[]}
                """;
        server.expect(requestTo(BASE + "/v1/wallets/B10001/movements?limit=50")).andRespond(json(page));
        server.expect(requestTo(BASE + "/v1/wallets/B10001/movements?limit=50&cursor=same")).andRespond(json(page));

        assertThatThrownBy(() -> adapter.movements("B10001", null, null))
                .isInstanceOf(MalformedProviderResponse.class)
                .hasMessageContaining("repeated cursor");
    }

    @Test
    void rejectsAMissingFieldAndAnUnknownKind() {
        server.expect(requestTo(BASE + "/v1/wallets/B10001/balance")).andRespond(json("""
                {"acct":"B10001","ccy":"USD","as_of":1767225600000}
                """));
        server.expect(requestTo(BASE + "/v1/wallets/B10001/movements?limit=50")).andRespond(json("""
                {"acct":"B10001","next_cursor":null,"results":[
                  {"txn":"X","amt_minor":1,"ccy":"USD","kind":"Z","posted_ms":1767000000000}]}
                """));

        assertThatThrownBy(() -> adapter.balances("B10001"))
                .isInstanceOf(MalformedProviderResponse.class)
                .hasMessageContaining("missing ledger_minor")
                .extracting(error -> ((MalformedProviderResponse) error).code())
                .isEqualTo("incomplete_response");
        assertThatThrownBy(() -> adapter.movements("B10001", null, null))
                .isInstanceOf(MalformedProviderResponse.class)
                .hasMessageContaining("invalid kind");
    }

    @Test
    void rejectsMismatchedAccountWithoutLeakingAccountNumbers() {
        server.expect(requestTo(BASE + "/v1/wallets/B10001/balance")).andRespond(json("""
                {"acct":"B99999","ledger_minor":100,"ccy":"USD","as_of":1767225600000,"balance_type":"LEDGER"}
                """));

        assertThatThrownBy(() -> adapter.balances("B10001"))
                .isInstanceOf(MalformedProviderResponse.class)
                .hasMessageContaining("account mismatch")
                .satisfies(ex -> assertThat(ex.getMessage()).doesNotContain("B10001").doesNotContain("B99999"));
    }

    private static ResponseCreator json(String body) {
        return withSuccess(body, MediaType.APPLICATION_JSON);
    }
}
