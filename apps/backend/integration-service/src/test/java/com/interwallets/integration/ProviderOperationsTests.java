package com.interwallets.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withResourceNotFound;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServiceUnavailable;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.interwallets.integration.api.internal.ProviderOperationsController;
import com.interwallets.integration.application.OperationGrantVerifier;
import com.interwallets.integration.domain.port.ProviderOperation;
import com.interwallets.integration.infrastructure.adapter.ProviderAdapterRegistry;
import com.interwallets.integration.infrastructure.adapter.SimAProviderAdapter;
import com.interwallets.integration.infrastructure.adapter.SimBProviderAdapter;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class ProviderOperationsTests {
    @Test
    void refusesExpiredFactorBeforeContactingTheProvider() {
        var registry = mock(ProviderAdapterRegistry.class);
        var controller = new ProviderOperationsController(registry, mock(OperationGrantVerifier.class), 60);
        var debit = new ProviderOperation("A-0001", "customer-1", UUID.randomUUID(), "DEBIT",
                100, "ARS", null, UUID.randomUUID());
        long now = Instant.now().getEpochSecond();
        var jwt = Jwt.withTokenValue("test").header("alg", "RS256")
                .claim("acr", "2").claim("otp_verified_at", now - 90).build();

        var outcome = controller.execute("sim-a", debit.account(), debit, now + 60, "proof", jwt);

        assertThat(outcome.status()).isEqualTo("NOT_DISPATCHED");
        assertThat(outcome.rejection()).isEqualTo("recent_otp_required");
        verifyNoInteractions(registry);
    }

    @Test
    void normalizesWithoutRetryingWrites() {
        var builder = RestClient.builder().baseUrl("http://provider");
        var server = MockRestServiceServer.bindTo(builder).build();
        var a = new SimAProviderAdapter(builder.build());
        var b = new SimBProviderAdapter(builder.build());
        UUID ref = UUID.randomUUID();
        var op = new ProviderOperation("A-0002", "customer-1", ref, "DEBIT", 10000, "USD", null, UUID.randomUUID());
        var credit = new ProviderOperation("B10001", "customer-2", UUID.randomUUID(), "CREDIT", 10000, "USD", null, op.orderId());

        server.expect(requestTo("http://provider/accounts/A-0002/debit"))
                .andExpect(header("X-Holder", "customer-1"))
                .andExpect(content().json("{\"amount\":100.00}"))
                .andRespond(withSuccess("{\"status\":\"ACCEPTED\",\"providerRef\":\"a1\"}", MediaType.APPLICATION_JSON));
        server.expect(requestTo("http://provider/v1/wallets/B10001/credit"))
                .andExpect(header("X-Holder", "customer-2"))
                .andExpect(content().json("{\"amountMinor\":10000}")).andRespond(withServiceUnavailable());
        server.expect(requestTo("http://provider/accounts/A-0002/operations/" + ref)).andRespond(withResourceNotFound());
        server.expect(requestTo("http://provider/accounts/A-0002/operations/" + ref))
                .andRespond(withSuccess("{\"status\":\"ACCEPTED\"}", MediaType.APPLICATION_JSON));
        server.expect(requestTo("http://provider/accounts/A-0002/operations/" + ref))
                .andRespond(withSuccess("{\"status\":\"REJECTED\",\"reason\":\"balance\"}", MediaType.APPLICATION_JSON));
        assertThat(a.execute(op).status()).isEqualTo("CONFIRMED");
        assertThat(b.execute(credit).status()).isEqualTo("UNKNOWN");
        assertThat(a.lookup(op).status()).isEqualTo("UNKNOWN");
        assertThat(a.lookup(op).status()).isEqualTo("UNKNOWN");
        assertThat(a.lookup(op).rejection()).isEqualTo("balance");
        server.verify();
    }
}
