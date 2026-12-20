package com.interwallets.simb;

import static org.assertj.core.api.Assertions.assertThat;

import com.interwallets.simb.api.SimBWalletController;
import com.interwallets.simb.infrastructure.control.SimAdminEndpoint;
import com.interwallets.simb.infrastructure.control.SimControlState;
import java.time.Duration;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Instant;
import javax.sql.DataSource;
import org.junit.jupiter.api.AfterEach;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = "management.server.port=0")
@Testcontainers(disabledWithoutDocker = true)
class SimBApplicationTests {

    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17-alpine");

    @DynamicPropertySource
    static void datasourceProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private DataSource dataSource;

    @Value("${local.management.port}")
    private int managementPort;

    @LocalServerPort
    private int serverPort;

    @Autowired
    private SimBWalletController wallets;

    @Autowired
    private SimAdminEndpoint admin;

    @Autowired
    private SimControlState controlState;

    @AfterEach
    void resetControlState() {
        controlState.reset();
    }

    @Test
    void httpResetRestoresCompletePagesAndClearsRequestCounts() throws Exception {
        String base = "http://127.0.0.1:" + serverPort + "/v1/wallets";
        String admin = "http://127.0.0.1:" + managementPort + "/sim-admin";
        String balance = base + "/B10001/balance";
        try (HttpClient client = HttpClient.newHttpClient()) {
            exchange(client, admin, "{\"resetData\":true}");
            try {
                assertThat(exchange(client, admin, "{\"incomplete\":true}").path("incomplete").asBoolean()).isTrue();
                var accounts = exchange(client, base, null).path("results");
                assertThat(accounts.size()).isGreaterThan(1);
                assertThat(accounts.get(0).has("acct")).isFalse();
                assertThat(accounts.get(1).has("acct")).isTrue();
                var partial = exchange(client, balance, null);
                assertThat(partial.path("acct").asString()).isEqualTo("B10001");
                assertThat(partial.has("ledger_minor")).isFalse();
                var movements = exchange(client, base + "/B10001/movements", null).path("results");
                assertThat(movements.get(0).has("amt_minor")).isFalse();
                assertThat(exchange(client, base + "?cursor=ZZZZZZ", null).path("results").isEmpty()).isTrue();
                assertThat(exchange(client, base + "/B10001/movements?cursor=ZZZZZZ", null)
                        .path("results").isEmpty()).isTrue();
                var counts = exchange(client, admin, null).path("requestCounts");
                assertThat(counts.path("GET /v1/wallets/B10001/balance").asInt()).isEqualTo(1);
                assertThat(counts.path("__total__").asInt()).isEqualTo(5);
            } finally {
                exchange(client, admin, "{\"resetData\":true}");
            }
            var reset = exchange(client, admin, null);
            assertThat(reset.path("incomplete").asBoolean()).isFalse();
            assertThat(reset.path("requestCounts").size()).isZero();
            assertThat(exchange(client, base, null).path("results").get(0).has("acct")).isTrue();
            assertThat(exchange(client, base + "/B10001/movements", null)
                    .path("results").get(0).has("amt_minor")).isTrue();
            assertThat(exchange(client, balance, null).has("ledger_minor")).isTrue();
        }
    }

    private static JsonNode exchange(HttpClient client, String url, String body) throws Exception {
        var request = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(10));
        if (body != null) {
            request.header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(body));
        }
        var response = client.send(request.build(), HttpResponse.BodyHandlers.ofString());
        assertThat(response.statusCode()).as(url).isEqualTo(200);
        return new ObjectMapper().readTree(response.body());
    }

    @Test
    void contextLoads() {
    }

    @Test
    void migrationDatesTheSeedRelativeToNow() {
        assertFreshSeed();
    }

    @Test
    void resetDatesTheSeedRelativeToTheReset() {
        new ResourceDatabasePopulator(new ClassPathResource("db/sim-reset.sql")).execute(dataSource);

        assertFreshSeed();
    }

    /** The documented control-plane call: a JSON body with only resetData (the other parameters are optional). */
    @Test
    void simAdminResetsWithOnlyResetData() throws Exception {
        jdbc.update("UPDATE wallet_balance SET ledger_minor = 1");
        HttpRequest request = HttpRequest.newBuilder(
                        URI.create("http://localhost:" + managementPort + "/sim-admin"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString("{\"resetData\":true}"))
                .build();

        HttpResponse<String> response;
        try (HttpClient client = HttpClient.newHttpClient()) {
            response = client.send(request, HttpResponse.BodyHandlers.ofString());
        }

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM wallet_balance WHERE ledger_minor = 1", Integer.class)).isZero();
        assertFreshSeed();
    }

    @Test
    void incompleteModeOmitsRequiredWalletFields() {
        controlState.reset();
        assertThat(wallets.wallets(null, 10).get("results")).asList()
                .allSatisfy(item -> assertThat(item).isInstanceOf(java.util.Map.class));

        controlState.setIncomplete(true);
        var walletPage = (java.util.Map<?, ?>) wallets.wallets(null, 10);
        var walletItems = (java.util.List<?>) walletPage.get("results");
        assertThat(walletItems).isNotEmpty();
        assertThat(((java.util.Map<?, ?>) walletItems.get(0)).containsKey("acct")).isFalse();

        var balance = wallets.balance("B10001");
        assertThat(balance).doesNotContainKey("ledger_minor");

        var movements = (java.util.Map<?, ?>) wallets.movements("B10001", null, 10);
        var movementItems = (java.util.List<?>) movements.get("results");
        assertThat(movementItems).isNotEmpty();
        assertThat(((java.util.Map<?, ?>) movementItems.get(0)).containsKey("amt_minor")).isFalse();
    }

    @Test
    void adminConfiguresIncompleteStateAndReportsRequestCounts() {
        controlState.reset();
        var status = admin.configure(25L, 0.5, true, true, true, false);

        assertThat(status)
                .containsEntry("latencyMs", 25L)
                .containsEntry("failureRate", 0.5)
                .containsEntry("down", true)
                .containsEntry("staleData", true)
                .containsEntry("incomplete", true)
                .containsEntry("requestCounts", java.util.Map.of());
    }

    @Test
    void providerRequestsAreCountedByFaultFilter() throws Exception {
        controlState.reset();
        HttpRequest request = HttpRequest.newBuilder(
                        URI.create("http://localhost:" + serverPort + "/v1/wallets?limit=1"))
                .GET()
                .build();

        HttpResponse<String> response;
        try (HttpClient client = HttpClient.newHttpClient()) {
            response = client.send(request, HttpResponse.BodyHandlers.ofString());
        }

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(controlState.requestCounts())
                .containsEntry("GET /v1/wallets", 1L)
                .containsEntry("__total__", 1L);
    }

    /** RF-16, D-03: as_of about 5 minutes old; each transaction keeps its original distance (epoch millis). */
    private void assertFreshSeed() {
        long asOf = millis("SELECT as_of FROM wallet_balance WHERE acct = 'B10001'");
        Duration age = Duration.between(Instant.ofEpochMilli(asOf), Instant.now());
        assertThat(age).isBetween(Duration.ofMinutes(4), Duration.ofMinutes(6));

        long posted = millis("SELECT posted_ms FROM wallet_txn WHERE txn = 'B-TXN-0001'");
        assertThat(asOf - posted).isEqualTo(1767225600000L - 1767000000000L);
    }

    private long millis(String sql) {
        return jdbc.queryForObject(sql, Long.class);
    }
}
