package com.interwallets.integration.infrastructure.adapter;

import com.interwallets.integration.domain.port.ProviderAdapter;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.retry.RetryRegistry;
import io.micrometer.observation.ObservationRegistry;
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
 * ({@code resilience4j.*} in application.yml and the baseline/retry/cb/full profiles). OE7 adds sim-c the same way.
 * </p>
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
            ObservationRegistry observations,
            RetryRegistry retries,
            CircuitBreakerRegistry circuitBreakers) {
        this.properties = properties;
        this.restClients = restClients.getIfAvailable(RestClient::builder).clone().observationRegistry(observations);
        // B-11: the registries come from resilience4j-spring-boot (bound to resilience4j.*). Injecting them directly
        // makes a missing/incomplete configuration stop the application at startup instead of silently falling back
        // to defaults (getIfAvailable(RetryRegistry::ofDefaults)).
        this.retries = retries;
        this.circuitBreakers = circuitBreakers;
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

    // OE7: third provider, added after the reference version (oe7-referencia) with the same wiring as sim-a/sim-b.
    @Bean
    ProviderAdapter simCProviderAdapter() {
        return resilient(SimCProviderAdapter.PROVIDER_CODE,
                new SimCProviderAdapter(restClient(SimCProviderAdapter.PROVIDER_CODE)));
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
