package com.interwallets.gateway;

import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

/**
 * T-13 and T-14: the Redis rate limiter rejects a burst with 429 and keys the limit by JWT subject.
 * The routed services do not exist, so a request that passes the limiter ends in the circuit-breaker
 * fallback (503); only the limiter answers 429.
 */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
            "eureka.client.enabled=false",
            "GATEWAY_RATE_REPLENISH=1",
            "GATEWAY_RATE_BURST=2"
        })
@Import(GatewayTestTokens.JwtTestConfig.class)
@Testcontainers(disabledWithoutDocker = true)
class GatewayRateLimitTests {

    private static final String ROUTED_PATH = "/api/queries/accounts";

    @Container
    static final GenericContainer<?> REDIS = new GenericContainer<>(DockerImageName.parse("redis:7.4-alpine"))
            .withExposedPorts(6379);

    @DynamicPropertySource
    static void redisProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.data.redis.host", REDIS::getHost);
        registry.add("spring.data.redis.port", () -> REDIS.getMappedPort(6379));
    }

    @Value("${local.server.port}")
    private int port;

    private final HttpClient client = HttpClient.newHttpClient();

    @Test
    void burstAboveTheLimitIsRejectedWith429() throws Exception {
        List<Integer> statuses = burst(GatewayTestTokens.token(UUID.randomUUID().toString()), 5);

        assertNotEquals(429, statuses.get(0), "the first request is within the burst capacity");
        assertTrue(statuses.subList(1, statuses.size()).contains(429), "statuses: " + statuses);
    }

    @Test
    void theLimitIsPerUser() throws Exception {
        List<Integer> limited = burst(GatewayTestTokens.token(UUID.randomUUID().toString()), 5);
        assertTrue(limited.contains(429), "user A must be limited first: " + limited);

        int other = get(GatewayTestTokens.token(UUID.randomUUID().toString())).statusCode();

        assertNotEquals(429, other, "another user keeps their own quota");
    }

    private List<Integer> burst(String token, int requests) throws Exception {
        List<Integer> statuses = new ArrayList<>();
        for (int i = 0; i < requests; i++) {
            statuses.add(get(token).statusCode());
        }
        return statuses;
    }

    private HttpResponse<String> get(String token) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + ROUTED_PATH))
                .header("Authorization", "Bearer " + token)
                .GET()
                .build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }
}
