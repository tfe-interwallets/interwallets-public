package com.interwallets.transfer.infrastructure.config;

import com.interwallets.transfer.infrastructure.client.ConsentAccounts;
import com.interwallets.transfer.infrastructure.client.IntegrationProvider;
import com.interwallets.transfer.infrastructure.client.OperationGrantIssuer;
import com.interwallets.transfer.infrastructure.client.ServiceIdentity;
import java.security.GeneralSecurityException;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

@Configuration
@ConditionalOnProperty(name = "app.transfer.integrated", havingValue = "true")
public class TransferClients {
    public TransferClients(@Value("${app.transfer.mock-enabled:true}") boolean mock,
            @Value("${app.transfer.verification.enabled:false}") boolean verification,
            @Value("${app.outbox.enabled:false}") boolean outbox) {
        if (mock || !verification || !outbox) {
            throw new IllegalStateException("Integrated transfers require persistence, verification and outbox");
        }
    }

    static RestClient client(String url) {
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(2));
        factory.setReadTimeout(Duration.ofSeconds(5));
        return RestClient.builder().baseUrl(url).requestFactory(factory).build();
    }

    @Bean
    ServiceIdentity identity(@Value("${KEYCLOAK_ISSUER_URI}") String issuer,
            @Value("${TRANSFER_CLIENT_SECRET}") String secret) {
        return new ServiceIdentity(client(issuer), secret);
    }

    @Bean
    ConsentAccounts accounts(@Value("${CONSENT_SERVICE_URL}") String url, ServiceIdentity identity) {
        return new ConsentAccounts(client(url), identity);
    }

    @Bean
    IntegrationProvider provider(@Value("${INTEGRATION_SERVICE_URL}") String url, ServiceIdentity identity,
            @Value("${TRANSFER_GRANT_PRIVATE_KEY}") String key) throws GeneralSecurityException {
        return new IntegrationProvider(client(url), identity, new OperationGrantIssuer(key));
    }
}
