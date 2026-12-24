package com.interwallets.simc;

import static org.assertj.core.api.Assertions.assertThat;

import com.interwallets.simc.infrastructure.control.SimControlState;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = "management.server.port=0")
@Testcontainers(disabledWithoutDocker = true)
class SimCApplicationTests {

    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17-alpine");

    @DynamicPropertySource
    static void datasourceProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Value("${local.management.port}")
    private int managementPort;

    @LocalServerPort
    private int serverPort;

    @Autowired
    private SimControlState controlState;

    @AfterEach
    void resetControlState() {
        controlState.reset();
    }

    @Test
    void contextLoads() {
    }

    @Test
    void incompleteModeOmitsRequiredFieldsUntilReset() throws Exception {
        String base = "http://127.0.0.1:" + serverPort + "/api/cuentas";
        String admin = "http://127.0.0.1:" + managementPort + "/sim-admin";
        try (HttpClient client = HttpClient.newHttpClient()) {
            exchange(client, admin, "{\"resetData\":true}");
            try {
                assertThat(exchange(client, admin, "{\"incomplete\":true}").path("incomplete").asBoolean()).isTrue();
                var cuentas = exchange(client, base, null).path("cuentas");
                assertThat(cuentas.size()).isGreaterThan(1);
                assertThat(cuentas.get(0).has("numero")).isFalse();
                assertThat(cuentas.get(1).has("numero")).isTrue();
                var saldo = exchange(client, base + "/10001/saldo", null);
                assertThat(saldo.path("numero").asString()).isEqualTo("10001");
                assertThat(saldo.has("saldoDisponible")).isFalse();
                assertThat(saldo.has("moneda")).isTrue();
                assertThat(saldo.has("actualizado")).isTrue();
                var movimientos = exchange(client, base + "/10001/movimientos", null).path("movimientos");
                assertThat(movimientos.get(0).has("importe")).isFalse();
                assertThat(movimientos.get(1).has("importe")).isTrue();
            } finally {
                exchange(client, admin, "{\"resetData\":true}");
            }
            assertThat(exchange(client, admin, null).path("incomplete").asBoolean()).isFalse();
            assertThat(exchange(client, base, null).path("cuentas").get(0).has("numero")).isTrue();
            assertThat(exchange(client, base + "/10001/saldo", null).has("saldoDisponible")).isTrue();
            assertThat(exchange(client, base + "/10001/movimientos", null)
                    .path("movimientos").get(0).has("importe")).isTrue();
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
}
