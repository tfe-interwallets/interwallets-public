package com.interwallets.gateway;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

/**
 * Proves the gateway rejects anonymous requests and accepts a valid Keycloak-shaped JWT.
 * No Redis or Eureka is needed: both are contacted lazily per request.
 */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {"eureka.client.enabled=false"})
@Import(GatewayTestTokens.JwtTestConfig.class)
class GatewaySecurityTests {

    private static final String USER_ID = UUID.randomUUID().toString();

    @Value("${local.server.port}")
    private int port;

    @Test
    @ExtendWith(OutputCaptureExtension.class)
    void auditsRejectedAccessWithoutCredentialsOrPaths(CapturedOutput output) throws Exception {
        String jwt = token();
        assertEquals(401, get("/api/transfers/accounts?ref=private-sample", null).statusCode());
        assertEquals(403, get("/internal/private-sample", jwt).statusCode());
        String audit = String.join("\n", output.getAll().lines()
                .filter(line -> line.contains("access_audit ")).toList());
        assertTrue(audit.contains("sub=unknown method=GET area=transfers status=401"));
        assertTrue(audit.contains("sub=" + USER_ID + " method=GET area=other status=403"));
        assertTrue(!audit.contains(jwt) && !audit.contains("private-sample"));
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
    void rejectsExpiredJwt() throws Exception {
        assertEquals(401, get("/health-secured", token(Instant.now().minusSeconds(300))).statusCode());
    }

    @Test
    void doesNotExposeInternalOrAdminRoutes() throws Exception {
        assertEquals(403, get("/internal/ping", token()).statusCode());
        assertEquals(403, get("/sim-admin", token()).statusCode());
    }

    @Test
    void healthHidesDetailsEvenWithValidJwt() throws Exception {
        HttpResponse<String> response = get("/actuator/health", token());
        assertTrue(response.statusCode() == 200 || response.statusCode() == 503);
        assertTrue(response.body().contains("\"status\""));
        assertFalse(response.body().contains("\"components\""));
        assertFalse(response.body().contains("\"details\""));
        assertFalse(response.body().contains("discoveryClient"));
    }

    private HttpResponse<String> get(String path, String token) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path)).GET();
        if (token != null) {
            builder.header("Authorization", "Bearer " + token);
        }
        return HttpClient.newHttpClient().send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }

    private static String token() {
        return GatewayTestTokens.token(USER_ID);
    }

    private static String token(Instant expiresAt) {
        return GatewayTestTokens.token(USER_ID, expiresAt);
    }
}
