package com.interwallets.integration.infrastructure.adapter;

import com.interwallets.integration.domain.port.ProviderAdapter;
import com.interwallets.integration.domain.port.SimAProviderAdapter;
import com.interwallets.integration.domain.port.SimBProviderAdapter;
import com.interwallets.integration.domain.port.SimCProviderAdapter;
import java.util.List;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Registers the three adapter stubs as beans so {@link ProviderAdapterRegistry} can resolve them.
 *
 * <p>TODO: replace with {@code RestClient}/{@code WebClient} implementations configured per
 * provider (base URL, auth mode and resilience instance).</p>
 */
@Configuration
public class ProviderAdapterConfiguration {

    @Bean
    ProviderAdapter simAProviderAdapter() {
        return new SimAProviderAdapter();
    }

    @Bean
    ProviderAdapter simBProviderAdapter() {
        return new SimBProviderAdapter();
    }

    @Bean
    ProviderAdapter simCProviderAdapter() {
        return new SimCProviderAdapter();
    }
}
