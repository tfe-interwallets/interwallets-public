package com.interwallets.query.infrastructure.client;

import com.interwallets.query.application.MovementIds;
import com.interwallets.query.application.QueryProperties;
import com.interwallets.query.application.QueryReader;
import com.interwallets.query.application.RemoteQueryReader;
import io.micrometer.observation.ObservationRegistry;
import java.net.http.HttpClient;
import java.time.Clock;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/**
 * The real read model ({@code app.query.mock-enabled=false}, the default since Integración 3, fase 6). With
 * {@code true}, {@code MockQueryFixtures} answers instead: both implementations stay behind the switch.
 */
@Configuration
@EnableConfigurationProperties(QueryProperties.class)
@ConditionalOnProperty(name = "app.query.mock-enabled", havingValue = "false", matchIfMissing = true)
public class QueryReaderConfiguration {

    /** One downstream call may not outlive the query budget (3.5 s by default). */
    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(1);

    /**
     * Plain builder kept as the context default. Declaring only the load-balanced one replaces Boot's builder,
     * and the Eureka client then uses it for its own transport: it tries to resolve {@code eureka-server}
     * through the load balancer, never registers, and the gateway sees no query-service instances (503).
     */
    @Bean
    @Primary
    RestClient.Builder restClientBuilder() {
        return RestClient.builder();
    }

    /** Only for the downstream calls ({@code lb://} names); injected with the {@code @LoadBalanced} qualifier. */
    @Bean
    @LoadBalanced
    RestClient.Builder loadBalancedRestClientBuilder(ObservationRegistry registry) {
        return RestClient.builder().observationRegistry(registry);
    }

    @Bean
    ConsentServiceClient consentServiceClient(
            @LoadBalanced RestClient.Builder loadBalancedRestClientBuilder, QueryProperties properties) {
        return new ConsentServiceClient(client(loadBalancedRestClientBuilder, properties.consentUrl().toString(), properties));
    }

    @Bean
    IntegrationServiceClient integrationServiceClient(
            @LoadBalanced RestClient.Builder loadBalancedRestClientBuilder, QueryProperties properties) {
        return new IntegrationServiceClient(
                client(loadBalancedRestClientBuilder, properties.integrationUrl().toString(), properties));
    }

    /**
     * Never coexists with {@code MockQueryFixtures} (opposite conditions on the same switch). {@code @Primary} makes
     * the choice explicit without naming a bean in the controller, which would break the mock mode.
     */
    @Bean
    @Primary
    QueryReader remoteQueryReader(
            ConsentServiceClient consent, IntegrationServiceClient integration, QueryProperties properties,
            @Value("${QUERY_MOVEMENT_KEY:}") String movementKey) {
        return new RemoteQueryReader(consent, integration, properties, Clock.systemUTC(), new MovementIds(movementKey));
    }

    private static RestClient client(RestClient.Builder builder, String baseUrl, QueryProperties properties) {
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(CONNECT_TIMEOUT).build());
        factory.setReadTimeout(properties.budget());
        return builder.clone().baseUrl(baseUrl).requestFactory(factory).build();
    }
}
