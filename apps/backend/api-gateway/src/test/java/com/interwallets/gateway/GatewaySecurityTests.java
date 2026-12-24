package com.interwallets.gateway;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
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
        properties = {"eureka.client.enabled=false", "management.server.port=0"})
@Import(GatewayTestTokens.JwtTestConfig.class)
class GatewaySecurityTests {

    private static final String USER_ID = UUID.randomUUID().toString();
    private static final String BROWSER_ACCEPT = "text/html,application/xhtml+xml";

    @Value("${local.server.port}")
    private int port;

    @Value("${local.management.port}")
    private int managementPort;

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
    void actuatorIsNotServedOnTheApiPort() throws Exception {
        assertEquals(404, get("/actuator/health", null).statusCode());
        assertEquals(404, get("/actuator/info", token()).statusCode());
    }

    @Test
    void healthHidesDetailsEvenWithValidJwt() throws Exception {
        HttpResponse<String> response = get(managementPort, "/actuator/health", token());
        assertTrue(response.statusCode() == 200 || response.statusCode() == 503);
        assertTrue(response.body().contains("\"status\""));
        assertFalse(response.body().contains("\"components\""));
        assertFalse(response.body().contains("\"details\""));
        assertFalse(response.body().contains("discoveryClient"));
    }

    /** ZAP 100001: a browser-like Accept never gets an HTML error page from the gateway. */
    @Test
    void errorsAreProblemJsonEvenWhenTheClientAsksForHtml() throws Exception {
        for (String path : new String[] {"/", "/api", "/api?name=abc"}) {
            HttpResponse<String> response = get(port, path, token(), BROWSER_ACCEPT);

            assertEquals(404, response.statusCode(), path);
            assertEquals("application/problem+json",
                    response.headers().firstValue("Content-Type").orElse(""), path);
            assertTrue(response.body().contains("\"status\":404"), path);
            assertFalse(response.body().contains("<html"), path);
            assertEquals("same-origin",
                    response.headers().firstValue("Cross-Origin-Resource-Policy").orElse(""), path);
        }
    }

    /** ZAP 90004: success and rejection responses are same-origin only. */
    @Test
    void responsesCarryCrossOriginResourcePolicy() throws Exception {
        for (HttpResponse<String> response : List.of(
                get("/health-secured", token()), get("/health-secured", null))) {
            assertEquals("same-origin",
                    response.headers().firstValue("Cross-Origin-Resource-Policy").orElse(""),
                    "status " + response.statusCode());
        }
    }

    /** The circuit breaker forwards with the original method: every one the API uses must get the 503, not a 405. */
    @ParameterizedTest
    @ValueSource(strings = {"GET", "HEAD", "OPTIONS", "POST", "PUT", "PATCH", "DELETE"})
    void fallbackAnswers503ForEveryApiMethod(String method) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/fallback"))
                .header("Authorization", "Bearer " + token())
                .method(method, HttpRequest.BodyPublishers.noBody())
                .build();

        assertEquals(503, HttpClient.newHttpClient()
                .send(request, HttpResponse.BodyHandlers.ofString()).statusCode());
    }

    private HttpResponse<String> get(String path, String token) throws Exception {
        return get(port, path, token);
    }

    private HttpResponse<String> get(int targetPort, String path, String token) throws Exception {
        return get(targetPort, path, token, null);
    }

    private HttpResponse<String> get(int targetPort, String path, String token, String accept) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create("http://localhost:" + targetPort + path)).GET();
        if (accept != null) {
            builder.header("Accept", accept);
        }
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
