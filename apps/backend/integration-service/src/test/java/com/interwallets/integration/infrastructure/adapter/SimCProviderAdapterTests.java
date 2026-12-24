package com.interwallets.integration.infrastructure.adapter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withResourceNotFound;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.interwallets.common.model.Account;
import com.interwallets.common.model.Balance;
import com.interwallets.common.model.BalanceType;
import com.interwallets.common.model.Movement;
import com.interwallets.common.model.MovementDirection;
import com.interwallets.integration.domain.port.MalformedProviderResponse;
import com.interwallets.integration.domain.port.UnknownProviderAccountException;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.client.ResponseCreator;
import org.springframework.web.client.RestClient;

/** OE7: the third provider maps local dates, minor units as text and Spanish field names to the common model. */
class SimCProviderAdapterTests {

    private static final String BASE = "http://sim-c";
    private static final String MOVEMENTS = BASE + "/api/cuentas/10001/movimientos";
    /** 01/02/2026 00:00 in Buenos Aires (UTC-3). */
    private static final Instant FEB_1 = Instant.parse("2026-02-01T03:00:00Z");

    private MockRestServiceServer server;
    private SimCProviderAdapter adapter;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder().baseUrl(BASE);
        server = MockRestServiceServer.bindTo(builder).build();
        adapter = new SimCProviderAdapter(builder.build());
    }

    @Test
    void mapsTheAvailableBalanceFromMinorUnitsAndALocalDate() {
        server.expect(requestTo(BASE + "/api/cuentas/10001/saldo")).andRespond(json("""
                {"numero":"10001","saldoDisponible":"152000","moneda":"EUR","actualizado":"01/02/2026"}
                """));

        List<Balance> balances = adapter.balances("10001");

        assertThat(balances).containsExactly(new Balance(
                "10001", "sim-c", new BigDecimal("1520.00"), "EUR", BalanceType.AVAILABLE, FEB_1));
    }

    @Test
    void sendsTheRangeAsLocalDatesAndMapsTheMovementTypes() {
        server.expect(requestTo(MOVEMENTS + "?desde=15/01/2026&hasta=01/02/2026&desdeIndice=0&tamano=50"))
                .andRespond(json("""
                        {"numero":"10001","pagina":{"desdeIndice":0,"tamano":50,"total":2},"movimientos":[
                          {"movimiento":"C-MOV-0002","importe":"12050","moneda":"EUR","tipo":"DEBITO","fecha":"20/01/2026","detalle":"Supermercado"},
                          {"movimiento":"C-MOV-0001","importe":"50000","moneda":"EUR","tipo":"CREDITO","fecha":"15/01/2026","detalle":"Nomina"}]}
                        """));

        List<Movement> movements = adapter.movements(
                "10001", Instant.parse("2026-01-15T03:00:00Z"), Instant.parse("2026-02-01T23:00:00Z"));

        assertThat(movements).containsExactly(
                new Movement("C-MOV-0002", "10001", new BigDecimal("120.50"), "EUR", MovementDirection.DEBIT,
                        Instant.parse("2026-01-20T03:00:00Z"), "Supermercado"),
                new Movement("C-MOV-0001", "10001", new BigDecimal("500.00"), "EUR", MovementDirection.CREDIT,
                        Instant.parse("2026-01-15T03:00:00Z"), "Nomina"));
        server.verify();
    }

    @Test
    void filtersByInclusiveInstantsAfterReadingWholeDays() {
        server.expect(requestTo(MOVEMENTS + "?desde=15/01/2026&hasta=20/01/2026&desdeIndice=0&tamano=50"))
                .andRespond(json("""
                        {"numero":"10001","movimientos":[
                          {"movimiento":"a","importe":"1","moneda":"EUR","tipo":"DEBITO","fecha":"15/01/2026"},
                          {"movimiento":"b","importe":"2","moneda":"EUR","tipo":"CREDITO","fecha":"20/01/2026"}]}
                        """));
        assertThat(adapter.movements("10001", Instant.parse("2026-01-15T12:00:00Z"),
                Instant.parse("2026-01-20T03:00:00Z"))).extracting(Movement::occurredAt)
                .containsExactly(Instant.parse("2026-01-20T03:00:00Z"));
        server.verify();
    }

    @Test
    void readsTheNextPageAfterAFullOneAndStopsOnAShortPage() {
        String fullPage = IntStream.range(0, SimCProviderAdapter.PAGE_SIZE)
                .mapToObj(i -> item("C-%03d".formatted(i)))
                .collect(Collectors.joining(",", "{\"numero\":\"10001\",\"movimientos\":[", "]}"));
        server.expect(requestTo(MOVEMENTS + "?desdeIndice=0&tamano=50")).andRespond(json(fullPage));
        server.expect(requestTo(MOVEMENTS + "?desdeIndice=50&tamano=50")).andRespond(json(
                "{\"numero\":\"10001\",\"movimientos\":[" + item("C-LAST") + "]}"));

        List<Movement> movements = adapter.movements("10001", null, null);

        assertThat(movements).hasSize(SimCProviderAdapter.PAGE_SIZE + 1);
        assertThat(movements.getLast().externalMovementId()).isEqualTo("C-LAST");
        server.verify();
    }

    @Test
    void keepsTheAccountsOfTheHolderWithAMaskedReference() {
        server.expect(requestTo(BASE + "/api/cuentas")).andRespond(json("""
                {"total":3,"cuentas":[
                  {"numero":"10001","titular":"cliente-3","moneda":"EUR"},
                  {"numero":"10002","titular":"cliente-3","moneda":"ARS"},
                  {"numero":"20001","titular":"cliente-9","moneda":"USD"}]}
                """));

        List<Account> accounts = adapter.accounts("cliente-3");

        assertThat(accounts).containsExactly(
                new Account("10001", "sim-c", "EUR", "****0001"),
                new Account("10002", "sim-c", "ARS", "****0002"));
    }

    @Test
    void rejectsMalformedAmountsDatesTypesAndMissingFields() {
        server.expect(requestTo(BASE + "/api/cuentas/10001/saldo")).andRespond(json("""
                {"numero":"10001","saldoDisponible":"15.20","moneda":"EUR","actualizado":"01/02/2026"}
                """));
        server.expect(requestTo(BASE + "/api/cuentas/10001/saldo")).andRespond(json("""
                {"numero":"10001","saldoDisponible":"152000","moneda":"EUR","actualizado":"2026-02-01"}
                """));
        server.expect(requestTo(BASE + "/api/cuentas/10001/saldo")).andRespond(json("""
                {"numero":"10001","moneda":"EUR","actualizado":"01/02/2026"}
                """));
        server.expect(requestTo(MOVEMENTS + "?desdeIndice=0&tamano=50")).andRespond(json("""
                {"numero":"10001","movimientos":[
                  {"movimiento":"X","importe":"1","moneda":"EUR","tipo":"TRASPASO","fecha":"20/01/2026"}]}
                """));

        assertThatThrownBy(() -> adapter.balances("10001"))
                .isInstanceOf(MalformedProviderResponse.class).hasMessageContaining("invalid saldoDisponible");
        assertThatThrownBy(() -> adapter.balances("10001"))
                .isInstanceOf(MalformedProviderResponse.class).hasMessageContaining("invalid actualizado");
        assertThatThrownBy(() -> adapter.balances("10001"))
                .isInstanceOf(MalformedProviderResponse.class).hasMessageContaining("missing saldoDisponible");
        assertThatThrownBy(() -> adapter.movements("10001", null, null))
                .isInstanceOf(MalformedProviderResponse.class).hasMessageContaining("invalid tipo");
    }

    /** RF-39: the bodies sim-c answers with {@code POST /sim-admin?incomplete=true}. */
    @Test
    void theIncompleteModeOfTheSimulatorIsAnIncompleteResponse() {
        server.expect(requestTo(BASE + "/api/cuentas")).andRespond(json("""
                {"total":2,"cuentas":[
                  {"titular":"cliente-3","moneda":"EUR"},
                  {"numero":"10002","titular":"cliente-3","moneda":"ARS"}]}
                """));
        server.expect(requestTo(BASE + "/api/cuentas/10001/saldo")).andRespond(json("""
                {"numero":"10001","moneda":"EUR","actualizado":"01/02/2026"}
                """));
        server.expect(requestTo(MOVEMENTS + "?desdeIndice=0&tamano=50")).andRespond(json("""
                {"numero":"10001","movimientos":[
                  {"movimiento":"C-MOV-0002","moneda":"EUR","tipo":"DEBITO","fecha":"20/01/2026"}]}
                """));

        assertIncomplete(() -> adapter.accounts("cliente-3"), "missing numero");
        assertIncomplete(() -> adapter.balances("10001"), "missing saldoDisponible");
        assertIncomplete(() -> adapter.movements("10001", null, null), "missing importe");
        server.verify();
    }

    private static void assertIncomplete(ThrowingCallable call, String message) {
        assertThatThrownBy(call)
                .isInstanceOf(MalformedProviderResponse.class)
                .hasMessageContaining(message)
                .extracting(error -> ((MalformedProviderResponse) error).code())
                .isEqualTo("incomplete_response");
    }

    @Test
    void rejectsAMismatchedAccountWithoutLeakingAccountNumbers() {
        server.expect(requestTo(BASE + "/api/cuentas/10001/saldo")).andRespond(json("""
                {"numero":"19999","saldoDisponible":"100","moneda":"EUR","actualizado":"01/02/2026"}
                """));

        assertThatThrownBy(() -> adapter.balances("10001"))
                .isInstanceOf(MalformedProviderResponse.class)
                .hasMessageContaining("account mismatch")
                .satisfies(ex -> assertThat(ex.getMessage()).doesNotContain("10001").doesNotContain("19999"));
    }

    @Test
    void anUnknownAccountIsNotAProviderFailure() {
        server.expect(requestTo(BASE + "/api/cuentas/99999/saldo")).andRespond(withResourceNotFound());

        assertThatThrownBy(() -> adapter.balances("99999")).isInstanceOf(UnknownProviderAccountException.class);
    }

    @Test
    void theWritesStayNotImplemented() {
        assertThat(adapter.supportedOperations()).containsExactlyInAnyOrder("accounts:read", "balances:read", "movements:read");
        assertThat(adapter.capabilities()).filteredOn(c -> c.resource().equals("transfers"))
                .hasSize(2).allMatch(c -> !c.supported());
        assertThat(adapter.debit("10001", BigDecimal.ONE, "EUR", "ref").error().code()).isEqualTo("NOT_IMPLEMENTED");
        assertThat(adapter.credit("10001", BigDecimal.ONE, "EUR", "ref").error().code()).isEqualTo("NOT_IMPLEMENTED");
    }

    private static String item(String id) {
        return """
                {"movimiento":"%s","importe":"100","moneda":"EUR","tipo":"CREDITO","fecha":"10/01/2026"}""".formatted(id);
    }

    private static ResponseCreator json(String body) {
        return withSuccess(body, MediaType.APPLICATION_JSON);
    }
}
