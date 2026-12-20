package com.interwallets.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.retry.RetryRegistry;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
            "eureka.client.enabled=false",
            // Nothing listens on port 1: the reads fail fast as «provider unavailable».
            "app.providers.sim-a.base-url=http://127.0.0.1:1",
            "app.providers.sim-b.base-url=http://127.0.0.1:1"
        })
@Import(IntegrationServiceApplicationTests.JwtTestConfig.class)
@Testcontainers(disabledWithoutDocker = true)
@ActiveProfiles("baseline")
class IntegrationServiceApplicationTests {

    private static final String ISSUER = "http://localhost:8180/realms/interwallets";
    private static final String AUDIENCE = "interwallets-api";
    private static final String USER_ID = UUID.randomUUID().toString();
    private static final KeyPair KEY_PAIR = generateKeyPair();

    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17-alpine");

    @Value("${local.server.port}")
    private int port;

    @Autowired
    private CircuitBreakerRegistry circuitBreakers;

    @Autowired
    private RetryRegistry retries;

    @DynamicPropertySource
    static void datasourceProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Test
    void contextLoads() {
    }

    @Test
    void rejectsRequestWithoutJwt() throws Exception {
        assertEquals(401, get("/health-secured", null).statusCode());
    }

    @Test
    void acceptsValidJwt() throws Exception {
        HttpResponse<String> response = get("/health-secured", token());

        assertEquals(200, response.statusCode());
        assertTrue(response.body().contains(USER_ID));
    }

    @Test
    void bindsTheResilienceInstancesOfEachProvider() {
        // minimum-number-of-calls: 1000 and max-attempts: 1 come from application.yml (baseline profile).
        assertEquals(1000, circuitBreakers.circuitBreaker("sim-a").getCircuitBreakerConfig().getMinimumNumberOfCalls());
        assertEquals(1, retries.retry("sim-b").getRetryConfig().getMaxAttempts());
    }

    @Test
    void baselineCircuitBreakerStaysClosedAfterOneHundredFailures() {
        // OE6: Resilience4j clamps minimumNumberOfCalls to slidingWindowSize on count-based
        // windows. application-baseline.yml must keep the window >= 1000, otherwise 20 failures
        // at 100% would open a CB that is supposed to be ineffective in the baseline.
        CircuitBreaker cb = circuitBreakers.circuitBreaker("sim-b");
        assertEquals(1000, cb.getCircuitBreakerConfig().getSlidingWindowSize());
        assertEquals(1000, cb.getCircuitBreakerConfig().getMinimumNumberOfCalls());
        for (int i = 0; i < 100; i++) {
            cb.onError(0, TimeUnit.NANOSECONDS, new IllegalStateException("forced failure " + i));
        }
        assertEquals(CircuitBreaker.State.CLOSED, cb.getState());
    }

    @Test
    void answers404ForAnUnknownProvider() throws Exception {
        HttpResponse<String> response = get("/internal/integration/providers/sim-x/accounts/X/balances", token());

        assertEquals(404, response.statusCode());
        assertTrue(response.body().contains("\"code\":\"provider_not_found\""));
    }

    @Test
    void answers503WhenTheProviderDoesNotAnswer() throws Exception {
        HttpResponse<String> response = get("/internal/integration/providers/sim-a/accounts/A-0001/balances", token());

        assertEquals(503, response.statusCode());
        assertTrue(response.body().contains("\"code\":\"provider_unavailable\""));
        assertTrue(response.body().contains("\"retryable\":true"));
        // RNF-41: the error body never carries the provider's external account id.
        assertFalse(response.body().contains("A-0001"));
    }

    @Test
    void requiresTheAccountsReadScope() throws Exception {
        assertEquals(401, get("/internal/integration/providers/sim-a/accounts/A-0001/movements", null).statusCode());
        assertEquals(403, get(
                "/internal/integration/providers/sim-a/accounts/A-0001/movements",
                token("transfers:write")).statusCode());
    }

    private HttpResponse<String> get(String path, String token) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path)).GET();
        if (token != null) {
            builder.header("Authorization", "Bearer " + token);
        }
        return HttpClient.newHttpClient().send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }

    private static String token() {
        return token("accounts:read transfers:write");
    }

    private static String token(String scope) {
        RSAKey rsaKey = new RSAKey.Builder((RSAPublicKey) KEY_PAIR.getPublic())
                .privateKey((RSAPrivateKey) KEY_PAIR.getPrivate())
                .keyID("test")
                .build();
        JwtEncoder encoder = new NimbusJwtEncoder(new ImmutableJWKSet<>(new JWKSet(rsaKey)));
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(ISSUER)
                .subject(USER_ID)
                .audience(List.of(AUDIENCE))
                .issuedAt(now)
                .expiresAt(now.plusSeconds(300))
                .claim("scope", scope)
                .claim("realm_access", Map.of("roles", List.of("wallet-user")))
                .build();
        JwsHeader header = JwsHeader.with(SignatureAlgorithm.RS256).keyId("test").build();
        return encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }

    private static KeyPair generateKeyPair() {
        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(2048);
            return generator.generateKeyPair();
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }

    @TestConfiguration
    static class JwtTestConfig {

        @Bean
        @Primary
        JwtDecoder testJwtDecoder() {
            NimbusJwtDecoder decoder = NimbusJwtDecoder
                    .withPublicKey((RSAPublicKey) KEY_PAIR.getPublic())
                    .build();
            decoder.setJwtValidator(JwtValidators.createDefaultWithIssuer(ISSUER));
            return decoder;
        }
    }
}
