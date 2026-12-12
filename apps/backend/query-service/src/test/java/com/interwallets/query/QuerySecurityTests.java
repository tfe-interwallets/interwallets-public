package com.interwallets.query;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
import org.junit.jupiter.api.Test;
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

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {"eureka.client.enabled=false"})
@Import(QuerySecurityTests.JwtTestConfig.class)
class QuerySecurityTests {

    private static final String ISSUER = "http://localhost:8180/realms/interwallets";
    private static final String AUDIENCE = "interwallets-api";
    private static final String USER_ID = UUID.randomUUID().toString();
    private static final KeyPair KEY_PAIR = generateKeyPair();

    @Value("${local.server.port}")
    private int port;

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
    void acceptsAccountsReadScopeOnSkeletonQueryEndpoint() throws Exception {
        assertEquals(200, get("/api/queries/accounts", token()).statusCode());
    }

    // ⚠️ MOCK — INTEGRACIÓN 1: the endpoints below answer fixed in-memory data (MockQueryFixtures).

    @Test
    void mockBalancesRequireJwtAndReturnEveryWallet() throws Exception {
        assertEquals(401, get("/api/queries/balances", null).statusCode());

        HttpResponse<String> response = get("/api/queries/balances", token());

        assertEquals(200, response.statusCode());
        assertTrue(response.body().contains("\"Sauce\":{\"cents\":5840000"));
        assertTrue(response.body().contains("\"Junco\":{\"cents\":3440000"));
        assertTrue(response.body().contains("\"Ceibo\":{\"cents\":3260000"));
    }

    @Test
    void mockMovementsReturnHappyPathHistory() throws Exception {
        HttpResponse<String> response = get("/api/queries/movements", token());

        assertEquals(200, response.statusCode());
        assertTrue(response.body().contains("\"unavailableWallets\":[]"));
        assertTrue(response.body().contains("\"title\":\"Pago de internet (Hard Back)\""));
        assertTrue(response.body().contains("\"account\":\"junco-savings\""));
    }

    @Test
    void mockPerAccountRoutesAnswerKnownAccountsAndRejectUnknownOnes() throws Exception {
        HttpResponse<String> balance = get("/api/queries/accounts/sauce-main/balance", token());
        assertEquals(200, balance.statusCode());
        assertTrue(balance.body().contains("\"cents\":5840000"));

        HttpResponse<String> movements = get("/api/queries/accounts/ceibo-main/movements", token());
        assertEquals(200, movements.statusCode());
        assertTrue(movements.body().contains("\"title\":\"Ingreso a billetera (Hard Back)\""));

        assertEquals(404, get("/api/queries/accounts/unknown/balance", token()).statusCode());
        assertEquals(404, get("/api/queries/accounts/unknown/movements", token()).statusCode());
    }

    private HttpResponse<String> get(String path, String token) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path)).GET();
        if (token != null) {
            builder.header("Authorization", "Bearer " + token);
        }
        return HttpClient.newHttpClient().send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }

    private static String token() {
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
                // Space-separated, like real Keycloak tokens: guards the scope-splitting fix in common-security (KeycloakAuthorities).
                .claim("scope", "openid profile accounts:read")
                .claim("realm_access", Map.of("roles", List.of("wallet-viewer")))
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
