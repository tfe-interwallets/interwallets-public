package com.interwallets.query;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.interwallets.query.infrastructure.client.ConsentServiceClient;
import com.interwallets.query.infrastructure.client.IntegrationServiceClient;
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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.web.client.ExpectedCount;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

/**
 * C1 · RNF-02: query-service keeps no state of its own, so isolation between users rests on relaying the caller's
 * token to consent-service and integration-service. Two users with different {@code sub} must each get only the
 * accounts that consent-service resolves for their own token. Model: transfer-service {@code TransferControllerTests}.
 */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {"eureka.client.enabled=false", "app.query.mock-enabled=false"})
@Import(QueryCrossUserTests.ClientStubConfig.class)
class QueryCrossUserTests {

    private static final String ISSUER = "http://localhost:8180/realms/interwallets";
    private static final String AUDIENCE = "interwallets-api";
    private static final KeyPair KEY_PAIR = generateKeyPair();

    private static final String CONSENT_ACCOUNTS = "http://consent-service/internal/consent/accounts?scope=READ";
    private static final String ANA_ACCOUNT = "/internal/integration/providers/sim-a/accounts/A-0001";
    private static final String ANA_LINKED_ACCOUNT_ID = "00000000-0000-4000-8000-00000000a001";
    private static final String ANA_ACCOUNTS = """
            [{
              "id": "00000000-0000-4000-8000-00000000a001",
              "externalAccountId": "A-0001",
              "providerCode": "sim-a",
              "providerName": "Simulador A",
              "currency": "ARS",
              "maskedRef": "****0001"
            }]
            """;
    private static final String ANA_BALANCES = """
            [{
              "externalAccountId": "A-0001",
              "providerCode": "sim-a",
              "amount": 1250.7500,
              "currency": "ARS",
              "type": "AVAILABLE",
              "updatedAt": "2026-12-12T10:00:00Z"
            }]
            """;
    private static final String ANA_MOVEMENTS = """
            [{
              "externalMovementId": "OPEN-A-0001",
              "externalAccountId": "A-0001",
              "amount": 120.50,
              "currency": "ARS",
              "direction": "DEBIT",
              "occurredAt": "2026-12-11T15:30:00Z",
              "description": "groceries"
            }]
            """;

    private final String ana = token(UUID.randomUUID().toString());
    private final String bruno = token(UUID.randomUUID().toString());

    @Value("${local.server.port}")
    private int port;

    @Autowired
    private MockRestServiceServer consentServer;

    @Autowired
    private MockRestServiceServer integrationServer;

    @BeforeEach
    void resetServers() {
        consentServer.reset();
        integrationServer.reset();
    }

    @Test
    void aUserOnlySeesTheAccountsOfTheirOwnToken() throws Exception {
        expectConsent(ana, ANA_ACCOUNTS, 3);
        expectConsent(bruno, "[]", 3);
        expectIntegration(ana, 1);

        List<HttpResponse<String>> anaResponses = readEverything(ana);
        for (HttpResponse<String> response : anaResponses) {
            assertThat(response.statusCode()).isEqualTo(200);
            assertThat(response.body()).contains(ANA_LINKED_ACCOUNT_ID);
        }
        assertThat(anaResponses.get(1).body()).contains("125075");
        assertThat(anaResponses.get(2).body())
                .containsPattern("\"id\"\\s*:\\s*\"[A-Za-z0-9_-]{43}\"")
                .doesNotContain("OPEN-", "A-0001");

        for (HttpResponse<String> response : readEverything(bruno)) {
            assertThat(response.statusCode()).isEqualTo(200);
            assertNothingOfAna(response.body());
        }

        // Every downstream call carried the caller's own token, and integration never ran with Bruno's.
        consentServer.verify();
        integrationServer.verify();
    }

    @Test
    void alternatingUsersDoNotLeakThroughSharedState() throws Exception {
        expectConsent(ana, ANA_ACCOUNTS, 6);
        expectConsent(bruno, "[]", 3);
        expectIntegration(ana, 2);

        readEverything(ana);
        for (HttpResponse<String> response : readEverything(bruno)) {
            assertNothingOfAna(response.body());
        }
        for (HttpResponse<String> response : readEverything(ana)) {
            assertThat(response.body()).contains(ANA_LINKED_ACCOUNT_ID);
        }

        consentServer.verify();
        integrationServer.verify();
    }

    private static void assertNothingOfAna(String body) {
        assertThat(body)
                .doesNotContain(ANA_LINKED_ACCOUNT_ID)
                .doesNotContain("A-0001")
                .doesNotContain("****0001")
                .doesNotContain("OPEN-A-0001")
                .doesNotContain("125075");
    }

    private void expectConsent(String token, String body, int times) {
        consentServer.expect(ExpectedCount.times(times), requestTo(CONSENT_ACCOUNTS))
                .andExpect(header("Authorization", "Bearer " + token))
                .andRespond(withSuccess(body, MediaType.APPLICATION_JSON));
    }

    private void expectIntegration(String token, int times) {
        integrationServer.expect(ExpectedCount.times(times), requestTo("http://integration-service" + ANA_ACCOUNT + "/balances"))
                .andExpect(header("Authorization", "Bearer " + token))
                .andRespond(withSuccess(ANA_BALANCES, MediaType.APPLICATION_JSON));
        integrationServer.expect(ExpectedCount.times(times), requestTo("http://integration-service" + ANA_ACCOUNT + "/movements"))
                .andExpect(header("Authorization", "Bearer " + token))
                .andRespond(withSuccess(ANA_MOVEMENTS, MediaType.APPLICATION_JSON));
    }

    /** Accounts, balances and movements, in that order. */
    private List<HttpResponse<String>> readEverything(String token) throws Exception {
        return List.of(
                get("/api/queries/accounts", token),
                get("/api/queries/balances", token),
                get("/api/queries/movements", token));
    }

    private HttpResponse<String> get(String path, String token) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Authorization", "Bearer " + token)
                .GET()
                .build();
        try (HttpClient client = HttpClient.newHttpClient()) {
            return client.send(request, HttpResponse.BodyHandlers.ofString());
        }
    }

    private static String token(String sub) {
        RSAKey rsaKey = new RSAKey.Builder((RSAPublicKey) KEY_PAIR.getPublic())
                .privateKey((RSAPrivateKey) KEY_PAIR.getPrivate())
                .keyID("test")
                .build();
        JwtEncoder encoder = new NimbusJwtEncoder(new ImmutableJWKSet<>(new JWKSet(rsaKey)));
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(ISSUER)
                .subject(sub)
                .audience(List.of(AUDIENCE))
                .issuedAt(now)
                .expiresAt(now.plusSeconds(300))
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
    static class ClientStubConfig {

        // Unordered: the reader may call providers in any order; the Authorization matcher tells the users apart.
        private final RestClient.Builder consentBuilder = RestClient.builder().baseUrl("http://consent-service");
        private final MockRestServiceServer consentServer =
                MockRestServiceServer.bindTo(consentBuilder).ignoreExpectOrder(true).build();
        private final RestClient.Builder integrationBuilder = RestClient.builder().baseUrl("http://integration-service");
        private final MockRestServiceServer integrationServer =
                MockRestServiceServer.bindTo(integrationBuilder).ignoreExpectOrder(true).build();

        @Bean
        MockRestServiceServer consentServer() {
            return consentServer;
        }

        @Bean
        MockRestServiceServer integrationServer() {
            return integrationServer;
        }

        @Bean
        @Primary
        ConsentServiceClient testConsentClient() {
            return new ConsentServiceClient(consentBuilder.build());
        }

        @Bean
        @Primary
        IntegrationServiceClient testIntegrationClient() {
            return new IntegrationServiceClient(integrationBuilder.build());
        }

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
