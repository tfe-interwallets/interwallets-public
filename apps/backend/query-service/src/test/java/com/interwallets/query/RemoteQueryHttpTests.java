package com.interwallets.query;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServiceUnavailable;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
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
import org.springframework.http.HttpStatus;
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
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {"eureka.client.enabled=false", "app.query.mock-enabled=false"})
@Import(RemoteQueryHttpTests.ClientStubConfig.class)
class RemoteQueryHttpTests {

    private static final String ISSUER = "http://localhost:8180/realms/interwallets";
    private static final String AUDIENCE = "interwallets-api";
    private static final String USER_ID = UUID.randomUUID().toString();
    private static final KeyPair KEY_PAIR = generateKeyPair();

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
    void propagates401And403FromConsentServiceOverHttp() throws Exception {
        consentServer.expect(requestTo("http://consent-service/internal/consent/accounts?scope=READ"))
                .andRespond(withStatus(HttpStatus.UNAUTHORIZED));
        consentServer.expect(requestTo("http://consent-service/internal/consent/accounts?scope=READ"))
                .andRespond(withStatus(HttpStatus.FORBIDDEN));

        HttpResponse<String> unauthorized = get("/api/queries/balances");
        assertThat(unauthorized.statusCode()).isEqualTo(401);
        assertThat(unauthorized.body()).contains("\"code\":\"authorization_rejected\"");
        HttpResponse<String> forbidden = get("/api/queries/balances");
        assertThat(forbidden.statusCode()).isEqualTo(403);
        assertThat(forbidden.body()).contains("\"code\":\"authorization_rejected\"");
        consentServer.verify();
    }

    @Test
    void returns503WhenConsentIsUnavailableAnd200PartialWhenProviderIsUnavailable() throws Exception {
        consentServer.expect(requestTo("http://consent-service/internal/consent/accounts?scope=READ"))
                .andRespond(withServiceUnavailable());
        HttpResponse<String> unavailable = get("/api/queries/balances");
        assertThat(unavailable.statusCode()).isEqualTo(503);
        assertThat(unavailable.body()).contains("\"code\":\"consent_unavailable\"");
        assertThat(unavailable.body()).contains("\"type\":\"urn:interwallets:query:consent_unavailable\"");

        consentServer.reset();
        consentServer.expect(requestTo("http://consent-service/internal/consent/accounts?scope=READ"))
                .andRespond(withSuccess("""
                        [{
                          "id": "00000000-0000-4000-8000-00000000a001",
                          "externalAccountId": "A-0001",
                          "providerCode": "sim-a",
                          "providerName": "Simulador A",
                          "currency": "ARS",
                          "maskedRef": "****0001"
                        }]
                        """, MediaType.APPLICATION_JSON));
        integrationServer.expect(requestTo("http://integration-service/internal/integration/providers/sim-a/accounts/A-0001/balances"))
                .andRespond(withServiceUnavailable());

        HttpResponse<String> partial = get("/api/queries/balances");
        assertThat(partial.statusCode()).isEqualTo(200);
        assertThat(partial.body()).contains("\"status\":\"unavailable\"");
        assertThat(partial.body()).doesNotContain("A-0001");
    }

    @Test
    void doesNotMaskDeserializationErrorFromIntegrationAsPartial200() throws Exception {
        consentServer.expect(requestTo("http://consent-service/internal/consent/accounts?scope=READ"))
                .andRespond(withSuccess("""
                        [{
                          "id": "00000000-0000-4000-8000-00000000a001",
                          "externalAccountId": "A-0001",
                          "providerCode": "sim-a",
                          "providerName": "Simulador A",
                          "currency": "ARS",
                          "maskedRef": "****0001"
                        }]
                        """, MediaType.APPLICATION_JSON));
        integrationServer.expect(requestTo("http://integration-service/internal/integration/providers/sim-a/accounts/A-0001/balances"))
                .andRespond(withSuccess("{\"broken\":true}", MediaType.APPLICATION_JSON));

        HttpResponse<String> response = get("/api/queries/balances");
        assertThat(response.statusCode()).isEqualTo(500);
    }

    @Test
    void forwardsTheDateRangeToIntegration() throws Exception {
        consentServer.expect(requestTo("http://consent-service/internal/consent/accounts?scope=READ"))
                .andRespond(withSuccess("""
                        [{
                          "id": "00000000-0000-4000-8000-00000000a001",
                          "externalAccountId": "A-0001",
                          "providerCode": "sim-a",
                          "providerName": "Simulador A",
                          "currency": "ARS",
                          "maskedRef": "****0001"
                        }]
                        """, MediaType.APPLICATION_JSON));
        integrationServer.expect(requestTo("http://integration-service/internal/integration/providers/sim-a/accounts/A-0001/movements"
                        + "?from=2026-12-01T00:00:00Z&to=2026-12-07T23:59:59Z"))
                .andRespond(withSuccess("[]", MediaType.APPLICATION_JSON));

        HttpResponse<String> response = get(
                "/api/queries/movements?from=2026-12-01T00:00:00Z&to=2026-12-07T23:59:59Z");

        assertThat(response.statusCode()).isEqualTo(200);
        integrationServer.verify();
    }

    @Test
    void rejectsAnInvertedDateRangeWithoutCallingDownstream() throws Exception {
        HttpResponse<String> response =
                get("/api/queries/movements?from=2026-12-08T00:00:00Z&to=2026-12-01T00:00:00Z");

        assertThat(response.statusCode()).isEqualTo(400);
        assertThat(response.body()).contains("\"code\":\"invalid_range\"");
    }

    private HttpResponse<String> get(String path) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Authorization", "Bearer " + token())
                .GET()
                .build();
        return HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString());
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

        private final RestClient.Builder consentBuilder = RestClient.builder().baseUrl("http://consent-service");
        private final MockRestServiceServer consentServer = MockRestServiceServer.bindTo(consentBuilder).build();
        private final RestClient.Builder integrationBuilder = RestClient.builder().baseUrl("http://integration-service");
        private final MockRestServiceServer integrationServer = MockRestServiceServer.bindTo(integrationBuilder).build();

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
