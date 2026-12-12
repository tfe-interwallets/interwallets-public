package com.interwallets.integration.infrastructure.adapter;

import com.interwallets.integration.domain.port.ProviderAdapter;
import com.interwallets.integration.domain.port.SimAProviderAdapter;
import com.interwallets.integration.domain.port.SimBProviderAdapter;
import com.interwallets.integration.domain.port.SimCProviderAdapter;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.retry.RetryRegistry;
import java.net.http.HttpClient;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/**
 * Registers one adapter per provider so {@link ProviderAdapterRegistry} can resolve them.
 *
 * <p>Integración 3: sim-a and sim-b read the simulators over HTTP ({@code app.providers.<code>}: base URL and
 * timeouts) and their reads go through the Resilience4j instances named by {@code resilience-instance}
 * ({@code resilience4j.*} in application.yml and the baseline/retry/cb/full profiles). sim-c stays a stub until the
 * OE7 extension.</p>
 */
@Configuration
@EnableConfigurationProperties(ProviderProperties.class)
public class ProviderAdapterConfiguration {

    private final ProviderProperties properties;
    private final RestClient.Builder restClients;
    private final RetryRegistry retries;
    private final CircuitBreakerRegistry circuitBreakers;

    ProviderAdapterConfiguration(
            ProviderProperties properties,
            ObjectProvider<RestClient.Builder> restClients,
            ObjectProvider<RetryRegistry> retries,
            ObjectProvider<CircuitBreakerRegistry> circuitBreakers) {
        this.properties = properties;
        this.restClients = restClients.getIfAvailable(RestClient::builder);
        // The registries come from resilience4j-spring-boot3 (bound to resilience4j.*); defaults only as a fallback.
        this.retries = retries.getIfAvailable(RetryRegistry::ofDefaults);
        this.circuitBreakers = circuitBreakers.getIfAvailable(CircuitBreakerRegistry::ofDefaults);
    }

    @Bean
    ProviderAdapter simAProviderAdapter() {
        return resilient(SimAProviderAdapter.PROVIDER_CODE,
                new SimAProviderAdapter(restClient(SimAProviderAdapter.PROVIDER_CODE)));
    }

    @Bean
    ProviderAdapter simBProviderAdapter() {
        return resilient(SimBProviderAdapter.PROVIDER_CODE,
                new SimBProviderAdapter(restClient(SimBProviderAdapter.PROVIDER_CODE)));
    }

    // [OE7-EXTENSION] sim-c keeps the stub (empty reads) until the OE7 extension adds its real adapter.
    @Bean
    ProviderAdapter simCProviderAdapter() {
        return new SimCProviderAdapter();
    }

    private RestClient restClient(String code) {
        ProviderProperties.Provider provider = properties.provider(code);
        HttpClient http = HttpClient.newBuilder()
                .connectTimeout(provider.connectTimeout())
                .build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(http);
        factory.setReadTimeout(provider.readTimeout());
        return restClients.clone()
                .baseUrl(provider.baseUrl().toString())
                .requestFactory(factory)
                .build();
    }

    private ProviderAdapter resilient(String code, ProviderAdapter adapter) {
        String instance = properties.provider(code).resilienceInstance();
        String name = instance == null || instance.isBlank() ? code : instance;
        return new ResilientProviderAdapter(adapter, retries.retry(name), circuitBreakers.circuitBreaker(name));
    }
}
