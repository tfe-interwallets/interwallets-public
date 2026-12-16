package com.interwallets.transfer.infrastructure.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.interwallets.transfer.infrastructure.client.ConsentAccounts;
import com.interwallets.transfer.infrastructure.client.IntegrationProvider;
import com.interwallets.transfer.infrastructure.client.ServiceIdentity;
import java.security.KeyPairGenerator;
import java.util.Base64;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

class TransferClientsTests {
    @ParameterizedTest
    @CsvSource({"true,true,true", "false,false,true", "false,true,false"})
    void requiresDurableRecoveryAndEventDelivery(boolean mock, boolean verification, boolean outbox) {
        assertThatThrownBy(() -> new TransferClients(mock, verification, outbox))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void wiresIndependentClientsWithTheIntegratedProfile() throws Exception {
        var key = KeyPairGenerator.getInstance("Ed25519").generateKeyPair().getPrivate();
        new ApplicationContextRunner().withUserConfiguration(TransferClients.class)
                .withPropertyValues("app.transfer.integrated=true", "app.transfer.mock-enabled=false",
                        "app.transfer.verification.enabled=true", "app.outbox.enabled=true",
                        "KEYCLOAK_ISSUER_URI=http://issuer", "TRANSFER_CLIENT_SECRET=test",
                        "CONSENT_SERVICE_URL=http://consent", "INTEGRATION_SERVICE_URL=http://integration",
                        "TRANSFER_GRANT_PRIVATE_KEY=" + Base64.getEncoder().encodeToString(key.getEncoded()))
                .run(context -> assertThat(context).hasSingleBean(ServiceIdentity.class)
                        .hasSingleBean(ConsentAccounts.class).hasSingleBean(IntegrationProvider.class));
    }
}
