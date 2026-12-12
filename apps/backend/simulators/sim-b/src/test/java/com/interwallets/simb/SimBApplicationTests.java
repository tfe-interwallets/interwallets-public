package com.interwallets.simb;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Instant;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.boot.test.context.SpringBootTest;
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
