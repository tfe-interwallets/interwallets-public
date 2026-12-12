package com.interwallets.integration.infrastructure.adapter;

import java.net.URI;
import java.time.Duration;
import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * {@code app.providers.<code>}: where each provider lives and how long a read may take.
 *
 * @param providers per provider code
 */
@ConfigurationProperties("app")
public record ProviderProperties(Map<String, Provider> providers) {

    public ProviderProperties {
        providers = providers == null ? Map.of() : Map.copyOf(providers);
    }

    public Provider provider(String code) {
        Provider provider = providers.get(code);
        if (provider == null || provider.baseUrl() == null) {
            throw new IllegalStateException("Missing app.providers." + code + ".base-url");
        }
        return provider;
    }

    /**
     * @param baseUrl            provider root URL
     * @param connectTimeout     TCP connect timeout (provisional, D-16)
     * @param readTimeout        timeout of one HTTP read (provisional, D-16)
     * @param resilienceInstance name of the Resilience4j instances (retry and circuit breaker)
     */
    public record Provider(URI baseUrl, Duration connectTimeout, Duration readTimeout, String resilienceInstance) {

        public Provider {
            connectTimeout = connectTimeout == null ? Duration.ofSeconds(1) : connectTimeout;
            readTimeout = readTimeout == null ? Duration.ofSeconds(2) : readTimeout;
        }
    }
}
