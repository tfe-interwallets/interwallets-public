package com.interwallets.integration.infrastructure.adapter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.interwallets.integration.domain.port.ProviderAdapter;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.retry.RetryRegistry;
import java.net.URI;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.support.DefaultListableBeanFactory;
import org.springframework.web.client.RestClient;

/** One adapter per provider, wrapped in the Resilience4j instance its properties name (Integración 3). */
class ProviderAdapterConfigurationTests {

    private final RetryRegistry retries = RetryRegistry.ofDefaults();
    private final CircuitBreakerRegistry circuitBreakers = CircuitBreakerRegistry.ofDefaults();

    @Test
    void wrapsTheHttpAdaptersInTheirResilienceInstances() {
        ProviderAdapterConfiguration configuration = configuration(new ProviderProperties(Map.of(
                "sim-a", provider("http://sim-a", "baseline"),
                "sim-b", provider("http://sim-b", " "),
                "sim-c", provider("http://sim-c", "sim-c"))));

        ProviderAdapter simA = configuration.simAProviderAdapter();
        ProviderAdapter simB = configuration.simBProviderAdapter();

        assertThat(simA).isInstanceOf(ResilientProviderAdapter.class);
        assertThat(simA.providerCode()).isEqualTo("sim-a");
        assertThat(simB.providerCode()).isEqualTo("sim-b");
        // A named instance is used as is; a blank one falls back to the provider code.
        assertThat(retries.find("baseline")).isPresent();
        assertThat(circuitBreakers.find("sim-b")).isPresent();
        // OE7: the third provider gets the same wiring.
        ProviderAdapter simC = configuration.simCProviderAdapter();
        assertThat(simC).isInstanceOf(ResilientProviderAdapter.class);
        assertThat(simC.providerCode()).isEqualTo("sim-c");
        assertThat(circuitBreakers.find("sim-c")).isPresent();
    }

    @Test
    void aProviderWithoutBaseUrlStopsTheStartup() {
        ProviderAdapterConfiguration configuration = configuration(new ProviderProperties(null));

        assertThatThrownBy(configuration::simAProviderAdapter)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("app.providers.sim-a.base-url");
    }

    private ProviderAdapterConfiguration configuration(ProviderProperties properties) {
        DefaultListableBeanFactory beans = new DefaultListableBeanFactory();
        beans.registerSingleton("restClientBuilder", RestClient.builder());
        return new ProviderAdapterConfiguration(
                properties, beans.getBeanProvider(RestClient.Builder.class),
                io.micrometer.observation.ObservationRegistry.NOOP, retries, circuitBreakers);
    }

    private static ProviderProperties.Provider provider(String baseUrl, String instance) {
        return new ProviderProperties.Provider(URI.create(baseUrl), null, null, instance);
    }
}
