package com.interwallets.sima;

import static org.assertj.core.api.Assertions.assertThat;

import com.interwallets.sima.api.SimAAccountController;
import com.interwallets.sima.infrastructure.control.SimAdminEndpoint;
import com.interwallets.sima.infrastructure.control.SimControlState;
import java.sql.Timestamp;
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
class SimAApplicationTests {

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
    private SimAAccountController accounts;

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
        String base = "http://127.0.0.1:" + serverPort + "/accounts";
        String admin = "http://127.0.0.1:" + managementPort + "/sim-admin";
        String balance = base + "/A-0001/balance";
        try (HttpClient client = HttpClient.newHttpClient()) {
            exchange(client, admin, "{\"resetData\":true}");
            try {
                assertThat(exchange(client, admin, "{\"incomplete\":true}").path("incomplete").asBoolean()).isTrue();
                var accounts = exchange(client, base, null).path("items");
                assertThat(accounts.size()).isGreaterThan(1);
                assertThat(accounts.get(0).has("accountId")).isFalse();
                assertThat(accounts.get(1).has("accountId")).isTrue();
                var partial = exchange(client, balance, null);
                assertThat(partial.path("accountId").asString()).isEqualTo("A-0001");
                assertThat(partial.has("available")).isFalse();
                var movements = exchange(client, base + "/A-0001/movements", null).path("items");
                assertThat(movements.get(0).has("amount")).isFalse();
                assertThat(exchange(client, base + "?offset=99999", null).path("items").isEmpty()).isTrue();
                assertThat(exchange(client, base + "/A-0001/movements?offset=99999", null)
                        .path("items").isEmpty()).isTrue();
                var counts = exchange(client, admin, null).path("requestCounts");
                assertThat(counts.path("GET /accounts/A-0001/balance").asInt()).isEqualTo(1);
                assertThat(counts.path("__total__").asInt()).isEqualTo(5);
            } finally {
                exchange(client, admin, "{\"resetData\":true}");
            }
            var reset = exchange(client, admin, null);
            assertThat(reset.path("incomplete").asBoolean()).isFalse();
            assertThat(reset.path("requestCounts").size()).isZero();
            assertThat(exchange(client, base, null).path("items").get(0).has("accountId")).isTrue();
            assertThat(exchange(client, base + "/A-0001/movements", null)
                    .path("items").get(0).has("amount")).isTrue();
            assertThat(exchange(client, balance, null).has("available")).isTrue();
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
        jdbc.update("UPDATE sim_a_balance SET available_amount = 1");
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
        assertThat(jdbc.queryForObject("SELECT count(*) FROM sim_a_balance WHERE available_amount = 1", Integer.class)).isZero();
        assertFreshSeed();
    }

    @Test
    void incompleteModeOmitsRequiredAccountFields() {
        controlState.reset();
        assertThat(accounts.accounts(0, 20).get("items")).asList()
                .allSatisfy(item -> assertThat(item).isInstanceOf(java.util.Map.class));

        controlState.setIncomplete(true);
        var accountPage = (java.util.Map<?, ?>) accounts.accounts(0, 20);
        var accountItems = (java.util.List<?>) accountPage.get("items");
        assertThat(accountItems).isNotEmpty();
        assertThat(((java.util.Map<?, ?>) accountItems.get(0)).containsKey("accountId")).isFalse();

        var balance = accounts.balance("A-0001");
        assertThat(balance).doesNotContainKey("available");

        var movements = (java.util.Map<?, ?>) accounts.movements("A-0001", null, null, 0, 20);
        var movementItems = (java.util.List<?>) movements.get("items");
        assertThat(movementItems).isNotEmpty();
        assertThat(((java.util.Map<?, ?>) movementItems.get(0)).containsKey("amount")).isFalse();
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
                        URI.create("http://localhost:" + serverPort + "/accounts?limit=1"))
                .GET()
                .build();

        HttpResponse<String> response;
        try (HttpClient client = HttpClient.newHttpClient()) {
            response = client.send(request, HttpResponse.BodyHandlers.ofString());
        }

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(controlState.requestCounts())
                .containsEntry("GET /accounts", 1L)
                .containsEntry("__total__", 1L);
    }

    /** RF-16, D-03: balances about 5 minutes old; each movement keeps its original distance to the balance. */
    private void assertFreshSeed() {
        Instant balance = instant("SELECT updated_at FROM sim_a_balance WHERE account_id = 'A-0001'");
        assertThat(Duration.between(balance, Instant.now())).isBetween(Duration.ofMinutes(4), Duration.ofMinutes(6));

        // A-MOV-0003 was 2026-01-28T18:05Z with the balance at 2026-02-01T10:15Z: 3 days 16 h 10 min before.
        Instant movement = instant("SELECT occurred_at FROM sim_a_movement WHERE id = 'A-MOV-0003'");
        assertThat(Duration.between(movement, balance)).isEqualTo(Duration.ofDays(3).plusHours(16).plusMinutes(10));
        // The oldest movement (A-MOV-0001) is still within the 30-day filter of Movimientos.
        Instant oldest = instant("SELECT min(occurred_at) FROM sim_a_movement");
        assertThat(oldest).isAfter(Instant.now().minus(Duration.ofDays(30)));
    }

    private Instant instant(String sql) {
        return jdbc.queryForObject(sql, Timestamp.class).toInstant();
    }
}
