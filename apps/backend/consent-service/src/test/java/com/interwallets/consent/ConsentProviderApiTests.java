package com.interwallets.consent;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.interwallets.consent.application.ProviderLinkService;
import com.interwallets.consent.domain.account.LinkedAccountRepository;
import com.interwallets.consent.domain.consent.ConsentScope;
import com.interwallets.consent.domain.consent.ConsentRepository;
import com.interwallets.consent.domain.link.ProviderLink;
import com.interwallets.consent.domain.link.ProviderLinkRepository;
import com.interwallets.consent.domain.link.ProviderLinkStatus;
import com.interwallets.consent.support.MutableClock;
import com.interwallets.consent.support.TestJwt;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Persistent API {@code /api/consent/providers} against a real PostgreSQL 17 (Flyway V1 + V2, ddl validate).
 * Each test uses its own {@code sub}, so they share the database without interfering.
 */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "eureka.client.enabled=false",
                "spring.cloud.function.definition=",
                "spring.flyway.enabled=true",
                "app.consent.mock-enabled=false",
                "app.consent.ttl=P90D"
        })
@Import(ConsentProviderApiTests.TestConfig.class)
@Testcontainers(disabledWithoutDocker = true)
class ConsentProviderApiTests {

    private static final String PROVIDERS = "/api/consent/providers";
    private static final String INTERNAL_ACCOUNTS = "/internal/consent/accounts";
    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17-alpine");

    @DynamicPropertySource
    static void datasourceProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Value("${local.server.port}")
    private int port;

    @Autowired
    private MutableClock clock;

    @Autowired
    private ProviderLinkRepository links;

    @Autowired
    private ConsentRepository consents;

    @Autowired
    private LinkedAccountRepository linkedAccounts;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    @ExtendWith(OutputCaptureExtension.class)
    void rollbackLeavesNeitherLinkNorSuccessEvent(CapturedOutput output,
            @Autowired ProviderLinkService service, @Autowired PlatformTransactionManager manager) {
        String sub = newSub();
        new TransactionTemplate(manager).executeWithoutResult(status -> {
            service.link(sub, "sim-a", ConsentScope.READ);
            assertEquals(1, auditCount(sub));
            status.setRollbackOnly();
        });
        assertTrue(links.findByUserSubOrderByLinkedAtDesc(sub).isEmpty());
        assertEquals(0, auditCount(sub));
        assertFalse(output.getAll().contains("consent_audit action=link sub=" + sub));
        service.link(sub, "sim-a", ConsentScope.READ);
        assertEquals(1, auditCount(sub));
    }

    private int auditCount(String sub) {
        return jdbc.queryForObject("SELECT count(*) FROM consent_audit_event WHERE actor_sub = ?", Integer.class, sub);
    }

    @Test
    void rejectsRequestsWithoutJwt() throws Exception {
        assertEquals(401, send("GET", PROVIDERS, null, null).statusCode());
        assertEquals(401, send("POST", PROVIDERS + "/sim-a/link", null, null).statusCode());
        assertEquals(401, send("GET", INTERNAL_ACCOUNTS, null, null).statusCode());
    }

    /** RNF-37, T-02: expiry, audience, issuer and signature are checked on every request. */
    @Test
    void rejectsExpiredForeignOrForgedTokens() throws Exception {
        String sub = newSub();
        Instant now = Instant.now();
        // Expired well beyond the validator's 60 s clock skew.
        String expired = TestJwt.userWith(sub, claims -> claims
                .issuedAt(now.minus(Duration.ofMinutes(15)))
                .expiresAt(now.minus(Duration.ofMinutes(10))));
        String otherAudience = TestJwt.userWith(sub, claims -> claims.audience(List.of("another-api")));
        String otherIssuer = TestJwt.userWith(sub, claims -> claims.issuer("http://localhost:8180/realms/other"));
        String foreignKey = TestJwt.userSignedWithForeignKey(sub);
        String valid = TestJwt.user(sub);
        String tampered = tamperPayload(valid);

        for (String token : List.of(expired, otherAudience, otherIssuer, foreignKey, tampered)) {
            assertEquals(401, send("GET", PROVIDERS, token, null).statusCode());
            assertEquals(401, send("POST", PROVIDERS + "/sim-a/link", token, null).statusCode());
            assertEquals(401, send("GET", INTERNAL_ACCOUNTS, token, null).statusCode());
        }
        assertTrue(links.findByUserSubOrderByLinkedAtDesc(sub).isEmpty(), "no rejected token created a link");
        assertEquals(200, send("GET", PROVIDERS, valid, null).statusCode());
    }

    @Test
    void listsEveryProviderAsNotLinkedForANewUser() throws Exception {
        HttpResponse<String> response = send("GET", PROVIDERS, TestJwt.user(newSub()), null);

        assertEquals(200, response.statusCode());
        JsonNode body = JSON.readTree(response.body());
        // OE7: sim-c joins the two providers of the reference version.
        assertEquals(3, body.get("providers").size());
        for (String code : List.of("sim-a", "sim-b", "sim-c")) {
            assertEquals(!code.equals("sim-c"), provider(body, code).get("supportsTransfers").asBoolean());
            assertEquals("not_linked", provider(body, code).get("status").asString());
        }
        assertEquals(0, body.get("unavailable").size());
    }

    @Test
    void simCRejectsTransferAndKeepsReadAccess() throws Exception {
        String token = TestJwt.user(newSub());
        String path = PROVIDERS + "/sim-c/link";
        assertEquals(201, send("POST", path, token, null).statusCode());
        assertEquals(400, send("POST", path, token, "{\"scope\":\"TRANSFER\"}").statusCode());
        String accounts = send("GET", INTERNAL_ACCOUNTS + "?scope=READ", token, null).body();
        assertTrue(accounts.contains("10001") && accounts.contains("10002"));
        assertEquals("[]", send("GET", INTERNAL_ACCOUNTS + "?scope=TRANSFER", token, null).body());
    }

    @Test
    @ExtendWith(OutputCaptureExtension.class)
    void consentAuditIdentifiesTheActorAndOutcomeWithoutAccountNumbersOrBearerToken(CapturedOutput output)
            throws Exception {
        String sub = newSub();
        String token = TestJwt.user(sub);
        String path = PROVIDERS + "/sim-a/link";
        assertEquals(201, send("POST", path, token, null).statusCode());
        assertEquals(200, send("POST", path + "/renew", token, null).statusCode());
        assertEquals(200, send("DELETE", path, token, null).statusCode());

        var messages = output.getAll().lines()
                .filter(line -> line.contains("consent_audit ") && line.contains("sub=" + sub + " "))
                .map(line -> line.substring(line.indexOf("consent_audit ")))
                .toList();
        assertEquals(3, messages.size());
        assertEquals(3, auditCount(sub));
        org.junit.jupiter.api.Assertions.assertThrows(org.springframework.dao.DataAccessException.class,
                () -> jdbc.update("DELETE FROM consent_audit_event WHERE actor_sub = ?", sub));
        assertFalse(output.getAll().contains(token));
        assertFalse(output.getAll().contains("A-0001"));
        assertFalse(output.getAll().contains("A-0002"));
        String actor = " sub=" + sub + " provider=sim-a scope=";
        assertEquals(List.of(
                "consent_audit action=link" + actor + "READ outcome=created",
                "consent_audit action=renew" + actor + "READ outcome=renewed",
                "consent_audit action=revoke" + actor + "- outcome=revoked"), messages);
    }

    @Test
    void linkAssociatesMaskedAccountsAndIsIdempotent() throws Exception {
        String sub = newSub();

        HttpResponse<String> first = send("POST", PROVIDERS + "/sim-a/link", TestJwt.user(sub), null);
        assertEquals(201, first.statusCode(), "creating the link answers 201");
        JsonNode linked = JSON.readTree(first.body());
        assertEquals("linked", linked.get("status").asString());
        assertEquals("READ", linked.get("scope").asString());
        assertEquals("Simulador A", linked.get("name").asString());
        assertNotNull(linked.get("expiresAt").asString());
        assertEquals(2, linked.get("accounts").size());
        assertEquals("****0001", linked.get("accounts").get(0).get("maskedRef").asString());
        assertFalse(first.body().contains("A-0001"), "the public API never exposes the account number");

        assertEquals(200, send("POST", PROVIDERS + "/sim-a/link", TestJwt.user(sub), null).statusCode(),
                "linking again answers 200: the link already existed");

        List<ProviderLink> rows = links.findByUserSubOrderByLinkedAtDesc(sub);
        assertEquals(1, rows.size(), "linking twice does not duplicate the link");
        assertEquals(1, consents.findByLinkId(rows.getFirst().getId()).size());
        assertEquals(2, linkedAccounts.findByLinkId(rows.getFirst().getId()).size());

        JsonNode list = JSON.readTree(send("GET", PROVIDERS, TestJwt.user(sub), null).body());
        assertEquals("linked", provider(list, "sim-a").get("status").asString());
        assertEquals("not_linked", provider(list, "sim-b").get("status").asString());
    }

    @Test
    void revokeIsIdempotentAndLinkingAgainCreatesANewLink() throws Exception {
        String sub = newSub();
        String token = TestJwt.user(sub);
        send("POST", PROVIDERS + "/sim-b/link", token, null);
        assertTrue(send("GET", INTERNAL_ACCOUNTS, token, null).body().contains("B10001"));

        HttpResponse<String> revoked = send("DELETE", PROVIDERS + "/sim-b/link", token, null);
        assertEquals(200, revoked.statusCode());
        JsonNode revokedBody = JSON.readTree(revoked.body());
        assertEquals("revoked", revokedBody.get("status").asString());
        assertTrue(revokedBody.get("expiresAt").isNull());
        assertEquals("[]", send("GET", INTERNAL_ACCOUNTS, token, null).body(),
                "RF-06: after revoking, query and transfer no longer get the provider's accounts");
        assertEquals("[]", send("GET", INTERNAL_ACCOUNTS + "?scope=TRANSFER", token, null).body());

        HttpResponse<String> again = send("DELETE", PROVIDERS + "/sim-b/link", token, null);
        assertEquals(200, again.statusCode());
        assertEquals("revoked", JSON.readTree(again.body()).get("status").asString());

        assertEquals(409, send("POST", PROVIDERS + "/sim-b/link/renew", token, null).statusCode(),
                "a revoked link is not renewed: it is linked again");

        HttpResponse<String> relinked = send("POST", PROVIDERS + "/sim-b/link", token, null);
        assertEquals(201, relinked.statusCode(), "a revoked link is history: linking again creates a new one");
        assertEquals("linked", JSON.readTree(relinked.body()).get("status").asString());

        List<ProviderLink> rows = links.findByUserSubOrderByLinkedAtDesc(sub);
        assertEquals(2, rows.size());
        assertEquals(1, rows.stream().filter(link -> link.getStatus() == ProviderLinkStatus.REVOKED).count());
        assertTrue(consents.findByLinkId(rows.get(1).getId()).stream().allMatch(c -> c.getRevokedAt() != null));
    }

    @Test
    void unknownProviderOrMissingLinkAnswers404() throws Exception {
        String token = TestJwt.user(newSub());

        assertEquals(404, send("POST", PROVIDERS + "/sim-x/link", token, null).statusCode());
        assertEquals(404, send("DELETE", PROVIDERS + "/sim-x/link", token, null).statusCode());
        assertEquals(404, send("DELETE", PROVIDERS + "/sim-b/link", token, null).statusCode());

        HttpResponse<String> renew = send("POST", PROVIDERS + "/sim-b/link/renew", token, null);
        assertEquals(404, renew.statusCode());
        assertEquals("link_not_found", JSON.readTree(renew.body()).get("title").asString());
    }

    /** ZAP 100001: a wrong path or method answers problem+json, never the whitelabel HTML page. */
    @Test
    void wrongPathOrMethodAnswersProblemJsonEvenWhenTheClientAsksForHtml() throws Exception {
        String token = TestJwt.user(newSub());
        String[][] cases = {
                {"/api/consent", "404"},
                {"/api/consent?name=abc", "404"},
                {PROVIDERS + "/providerId", "404"},
                {PROVIDERS + "/providerId/link", "405"},
                {PROVIDERS + "/providerId/link/renew", "405"},
        };
        for (String[] c : cases) {
            HttpResponse<String> response = sendAccepting("GET", c[0], token, "text/html,application/xhtml+xml");

            assertEquals(Integer.parseInt(c[1]), response.statusCode(), c[0]);
            assertEquals("application/problem+json",
                    response.headers().firstValue("Content-Type").orElse(""), c[0]);
            assertFalse(response.body().contains("<html"), c[0]);
            assertEquals("same-origin",
                    response.headers().firstValue("Cross-Origin-Resource-Policy").orElse(""), c[0]);
        }
    }

    @Test
    void aUserNeverSeesOrChangesAnotherUsersLink() throws Exception {
        String ana = TestJwt.user(newSub());
        String bruno = TestJwt.user(newSub());
        send("POST", PROVIDERS + "/sim-a/link", ana, null);

        JsonNode brunoList = JSON.readTree(send("GET", PROVIDERS, bruno, null).body());
        assertEquals("not_linked", provider(brunoList, "sim-a").get("status").asString());
        assertEquals(404, send("DELETE", PROVIDERS + "/sim-a/link", bruno, null).statusCode());
        assertEquals(404, send("POST", PROVIDERS + "/sim-a/link/renew", bruno, null).statusCode());
        assertEquals("[]", send("GET", INTERNAL_ACCOUNTS, bruno, null).body());

        JsonNode anaList = JSON.readTree(send("GET", PROVIDERS, ana, null).body());
        assertEquals("linked", provider(anaList, "sim-a").get("status").asString());
    }

    /** C1: both users hold their own link to the same provider; one user's changes never reach the other's. */
    @Test
    void twoUsersLinkTheSameProviderIndependently() throws Exception {
        String anaSub = newSub();
        String ana = TestJwt.user(anaSub);
        String bruno = TestJwt.user(newSub());
        assertEquals(201, send("POST", PROVIDERS + "/sim-a/link", ana, null).statusCode());
        assertEquals(201, send("POST", PROVIDERS + "/sim-a/link", bruno, null).statusCode(),
                "Bruno's link is a new one, not Ana's");

        assertEquals(200, send("DELETE", PROVIDERS + "/sim-a/link", bruno, null).statusCode());
        assertEquals(409, send("POST", PROVIDERS + "/sim-a/link/renew", bruno, null).statusCode(),
                "Bruno's revoked link is not renewed through Ana's active one");

        JsonNode anaList = JSON.readTree(send("GET", PROVIDERS, ana, null).body());
        assertEquals("linked", provider(anaList, "sim-a").get("status").asString());
        assertTrue(send("GET", INTERNAL_ACCOUNTS, ana, null).body().contains("A-0001"));
        List<ProviderLink> anaLinks = links.findByUserSubOrderByLinkedAtDesc(anaSub);
        assertEquals(1, anaLinks.size());
        assertNull(anaLinks.getFirst().getRevokedAt());
        assertEquals("[]", send("GET", INTERNAL_ACCOUNTS, bruno, null).body());
    }

    /** C1: a TRANSFER consent of one user does not show up in another user's TRANSFER accounts. */
    @Test
    void transferScopeOfOneUserIsNotVisibleToAnother() throws Exception {
        String ana = TestJwt.user(newSub());
        String bruno = TestJwt.user(newSub());
        assertEquals(201, send("POST", PROVIDERS + "/sim-a/link", ana, "{\"scope\":\"TRANSFER\"}").statusCode());

        assertTrue(send("GET", INTERNAL_ACCOUNTS + "?scope=TRANSFER", ana, null).body().contains("A-0001"));
        assertEquals("[]", send("GET", INTERNAL_ACCOUNTS + "?scope=TRANSFER", bruno, null).body());
        assertEquals("[]", send("GET", INTERNAL_ACCOUNTS + "?scope=READ", bruno, null).body());
    }

    /** C1: transfer-service asking with Bruno as subject cannot use an account linked by Ana. */
    @Test
    void verifyDeniesAnotherUsersLinkedAccount() throws Exception {
        String anaSub = newSub();
        String bruno = newSub();
        String ana = TestJwt.user(anaSub);
        send("POST", PROVIDERS + "/sim-a/link", ana, "{\"scope\":\"TRANSFER\"}");
        String anaAccount = JSON.readTree(send("GET", INTERNAL_ACCOUNTS + "?scope=TRANSFER", ana, null).body())
                .get(0).get("id").asString();
        String service = TestJwt.userWith(newSub(), claims -> claims
                .claim("azp", "transfer-service")
                .claim("scope", "consent:verify"));

        HttpResponse<String> denied = send("POST", "/internal/consent/verify", service,
                "{\"subject\":\"%s\",\"linkedAccountId\":\"%s\",\"orderId\":\"%s\"}"
                        .formatted(bruno, anaAccount, UUID.randomUUID()));

        assertEquals(200, denied.statusCode());
        JsonNode decision = JSON.readTree(denied.body());
        assertFalse(decision.get("active").asBoolean());
        assertFalse(denied.body().contains("A-0001"), "a denied decision does not reveal Ana's account");
    }

    @Test
    void transferScopeNeedsTransfersWriteAndImpliesRead() throws Exception {
        String sub = newSub();
        String readOnly = TestJwt.token(sub, "accounts:read", "wallet-user");

        assertEquals(403, send("POST", PROVIDERS + "/sim-a/link", readOnly, "{\"scope\":\"TRANSFER\"}").statusCode());
        assertEquals(400, send("POST", PROVIDERS + "/sim-a/link", readOnly, "{\"scope\":\"ADMIN\"}").statusCode());
        assertEquals(201, send("POST", PROVIDERS + "/sim-a/link", readOnly, "{\"scope\":\"READ\"}").statusCode());

        assertEquals("[]", send("GET", INTERNAL_ACCOUNTS + "?scope=TRANSFER", TestJwt.user(sub), null).body());

        HttpResponse<String> upgraded =
                send("POST", PROVIDERS + "/sim-a/link", TestJwt.user(sub), "{\"scope\":\"transfer\"}");
        assertEquals(200, upgraded.statusCode());
        assertEquals("TRANSFER", JSON.readTree(upgraded.body()).get("scope").asString());

        assertTrue(send("GET", INTERNAL_ACCOUNTS + "?scope=TRANSFER", TestJwt.user(sub), null).body().contains("A-0001"));
        assertTrue(send("GET", INTERNAL_ACCOUNTS + "?scope=READ", TestJwt.user(sub), null).body().contains("A-0001"));

        JsonNode internal = JSON.readTree(send("GET", INTERNAL_ACCOUNTS, TestJwt.user(sub), null).body());
        assertEquals("Simulador A", internal.get(0).get("providerName").asString());
        assertEquals("sim-a", internal.get(0).get("providerCode").asString());
        UUID.fromString(internal.get(0).get("id").asString());

        // Linking again with the default READ does not downgrade a TRANSFER consent.
        HttpResponse<String> relinked = send("POST", PROVIDERS + "/sim-a/link", TestJwt.user(sub), null);
        assertEquals("TRANSFER", JSON.readTree(relinked.body()).get("scope").asString());
    }

    @Test
    void changesNeedTheWalletUserRole() throws Exception {
        String viewer = TestJwt.token(newSub(), TestJwt.ALL_SCOPES, "wallet-viewer");

        assertEquals(200, send("GET", PROVIDERS, viewer, null).statusCode());
        assertEquals(403, send("POST", PROVIDERS + "/sim-a/link", viewer, null).statusCode());
        assertEquals(403, send("DELETE", PROVIDERS + "/sim-a/link", viewer, null).statusCode());
    }

    @Test
    void anExpiredConsentBlocksTheAccountsUntilItIsRenewed() throws Exception {
        String sub = newSub();
        String token = TestJwt.user(sub);
        JsonNode linked = JSON.readTree(send("POST", PROVIDERS + "/sim-b/link", token, null).body());
        Instant firstExpiry = Instant.parse(linked.get("expiresAt").asString());
        assertTrue(send("GET", INTERNAL_ACCOUNTS, token, null).body().contains("B10001"));

        clock.advance(Duration.ofDays(91));

        assertEquals("[]", send("GET", INTERNAL_ACCOUNTS, token, null).body(), "T-18: expired consent");
        JsonNode list = JSON.readTree(send("GET", PROVIDERS, token, null).body());
        assertEquals("expired", provider(list, "sim-b").get("status").asString());
        assertEquals(ProviderLinkStatus.EXPIRED, links.findByUserSubOrderByLinkedAtDesc(sub).getFirst().getStatus());
        assertEquals(1, jdbc.queryForObject(
                "SELECT count(*) FROM consent_audit_event WHERE actor_sub = ? AND outcome = 'expired'",
                Integer.class, sub));

        HttpResponse<String> renewed = send("POST", PROVIDERS + "/sim-b/link/renew", token, null);
        assertEquals(200, renewed.statusCode());
        JsonNode renewedBody = JSON.readTree(renewed.body());
        assertEquals("linked", renewedBody.get("status").asString());
        assertTrue(Instant.parse(renewedBody.get("expiresAt").asString()).isAfter(firstExpiry));
        assertTrue(send("GET", INTERNAL_ACCOUNTS, token, null).body().contains("B10001"));
        assertEquals(1, links.findByUserSubOrderByLinkedAtDesc(sub).size(), "renewing does not unlink (RF-48)");
    }

    @Test
    void concurrentLinksLeaveASingleCurrentLink() throws Exception {
        String sub = newSub();
        String token = TestJwt.user(sub);
        CountDownLatch start = new CountDownLatch(1);
        Callable<Integer> linkCall = () -> {
            start.await();
            return send("POST", PROVIDERS + "/sim-a/link", token, null).statusCode();
        };

        List<Future<Integer>> results = new ArrayList<>();
        try (ExecutorService executor = Executors.newFixedThreadPool(4)) {
            for (int i = 0; i < 4; i++) {
                results.add(executor.submit(linkCall));
            }
            start.countDown();
            List<Integer> statuses = new ArrayList<>();
            for (Future<Integer> result : results) {
                statuses.add(result.get());
            }
            assertEquals(1, statuses.stream().filter(status -> status == 201).count(), "only one call creates it");
            assertTrue(statuses.stream().allMatch(status -> status == 200 || status == 201));
        }

        List<ProviderLink> rows = links.findByUserSubOrderByLinkedAtDesc(sub);
        assertEquals(1, rows.size());
        assertEquals(2, linkedAccounts.findByLinkId(rows.getFirst().getId()).size());
    }

    @Test
    void theMockIsSwitchedOffAndRealDataIsPersisted() throws Exception {
        String sub = newSub();
        send("POST", PROVIDERS + "/sim-a/link", TestJwt.user(sub), null);

        assertNotEquals(200, send("GET", "/api/consents/wallets", TestJwt.user(sub), null).statusCode());
        ProviderLink row = links.findByUserSubOrderByLinkedAtDesc(sub).getFirst();
        assertEquals("sim-a", row.getProviderCode());
        assertNull(row.getRevokedAt());
    }

    private static String newSub() {
        return UUID.randomUUID().toString();
    }

    /** Swaps the payload for one with another {@code sub}, keeping the original signature. */
    private static String tamperPayload(String token) {
        String[] parts = token.split("\\.");
        String payload = new String(Base64.getUrlDecoder().decode(parts[1]), StandardCharsets.UTF_8);
        String forged = payload.replaceFirst("\"sub\":\"[^\"]+\"", "\"sub\":\"someone-else\"");
        return parts[0] + "." + Base64.getUrlEncoder().withoutPadding()
                .encodeToString(forged.getBytes(StandardCharsets.UTF_8)) + "." + parts[2];
    }

    private static JsonNode provider(JsonNode body, String code) {
        JsonNode providers = body.get("providers");
        for (int i = 0; i < providers.size(); i++) {
            if (code.equals(providers.get(i).get("id").asString())) {
                return providers.get(i);
            }
        }
        throw new AssertionError("provider " + code + " not listed");
    }

    private HttpResponse<String> sendAccepting(String method, String path, String token, String accept)
            throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .method(method, HttpRequest.BodyPublishers.noBody())
                .header("Authorization", "Bearer " + token)
                .header("Accept", accept)
                .build();
        try (HttpClient client = HttpClient.newHttpClient()) {
            return client.send(request, HttpResponse.BodyHandlers.ofString());
        }
    }

    private HttpResponse<String> send(String method, String path, String token, String json) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .method(method, json == null
                        ? HttpRequest.BodyPublishers.noBody()
                        : HttpRequest.BodyPublishers.ofString(json));
        if (json != null) {
            builder.header("Content-Type", "application/json");
        }
        if (token != null) {
            builder.header("Authorization", "Bearer " + token);
        }
        try (HttpClient client = HttpClient.newHttpClient()) {
            return client.send(builder.build(), HttpResponse.BodyHandlers.ofString());
        }
    }

    @TestConfiguration
    static class TestConfig {

        @Bean
        @Primary
        JwtDecoder testJwtDecoder() {
            return TestJwt.decoder();
        }

        @Bean
        @Primary
        MutableClock testClock() {
            return new MutableClock();
        }
    }
}
