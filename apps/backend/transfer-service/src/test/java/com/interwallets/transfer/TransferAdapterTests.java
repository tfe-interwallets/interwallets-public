package com.interwallets.transfer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withResourceNotFound;

import com.interwallets.transfer.application.port.TransferAccounts.Account;
import com.interwallets.transfer.application.port.TransferProvider.Operation;
import com.interwallets.transfer.domain.LegStatus;
import com.interwallets.transfer.domain.LegType;
import com.interwallets.transfer.infrastructure.client.IntegrationProvider;
import com.interwallets.transfer.infrastructure.client.OperationGrantIssuer;
import com.interwallets.transfer.infrastructure.client.ServiceIdentity;
import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class TransferAdapterTests {
    @Test
    void refusesDemoInIntegratedMode() {
        new org.springframework.boot.test.context.runner.ApplicationContextRunner()
                .withUserConfiguration(com.interwallets.transfer.infrastructure.config.TransferClients.class)
                .withPropertyValues("app.transfer.integrated=true", "app.transfer.mock-enabled=true")
                .run(context -> org.assertj.core.api.Assertions.assertThat(context).hasFailed());
    }

    @Test
    void routesByOriginalReference() {
        var builder = RestClient.builder().baseUrl("http://integration");
        var server = MockRestServiceServer.bindTo(builder).build();
        var identity = mock(ServiceIdentity.class);
        when(identity.token()).thenReturn("test");
        var provider = new IntegrationProvider(builder.build(), identity, mock(OperationGrantIssuer.class));
        var op = new Operation(UUID.randomUUID(), LegType.CREDIT, new Account("sim-b", "B10001", "USD", "customer-2"),
                BigDecimal.TEN, UUID.randomUUID(), UUID.randomUUID(), null);
        server.expect(requestTo("http://integration/internal/integration/providers/sim-b/accounts/B10001/operations/"
                + op.reference() + "?orderId=" + op.orderId() + "&holder=customer-2")).andRespond(withResourceNotFound());
        assertThat(provider.lookup(op).status()).isEqualTo(LegStatus.UNKNOWN);
        server.verify();
    }
}
