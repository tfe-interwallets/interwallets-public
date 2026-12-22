package com.interwallets.audit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.interwallets.audit.infrastructure.messaging.TransferEventConsumer;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

@SpringBootTest(properties = {"eureka.client.enabled=false", "spring.cloud.function.definition="})
@Testcontainers(disabledWithoutDocker = true)
class TransferAuditTests {
    @Container
    static final PostgreSQLContainer DB = new PostgreSQLContainer("postgres:17-alpine");

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", DB::getJdbcUrl);
        registry.add("spring.flyway.user", DB::getUsername);
        registry.add("spring.flyway.password", DB::getPassword);
    }

    @Autowired TransferEventConsumer consumer;
    @Autowired JdbcTemplate jdbc;

    @Test
    @ExtendWith(OutputCaptureExtension.class)
    void discardsAnUnknownSourceBeforeAnyLegitimateDelivery(CapturedOutput output) {
        var event = UUID.randomUUID();
        var order = UUID.randomUUID();
        var correlation = UUID.randomUUID();
        var body = """
                {"eventId":"%s","orderId":"%s","sequence":1,"schemaVersion":1,
                 "type":"TransferCreated","source":"other","occurredAt":"2026-12-14T00:00:00Z",
                 "correlationId":"%s","payload":{"orderId":"%s","correlationId":"%s","status":"CREATED"}}
                """.formatted(event, order, correlation, order, correlation);
        byte[] key = order.toString().getBytes(StandardCharsets.UTF_8);
        String count = "SELECT count(*) FROM audit_event WHERE id = ?";
        consumer.receive(body.getBytes(StandardCharsets.UTF_8), key);
        assertThat(output.getAll()).contains("Discarding malformed transfer event")
                .doesNotContain(event.toString(), correlation.toString(), order.toString());
        assertThat(jdbc.queryForObject(count, Long.class, event)).isZero();

        consumer.receive(body.replace("\"other\"", "\"transfer-service\"").getBytes(StandardCharsets.UTF_8), key);
        assertThat(jdbc.queryForObject(count, Long.class, event)).isEqualTo(1L);
    }

    @Test
    void deduplicatesOutOfOrderEvents() {
        var order = UUID.randomUUID();
        var correlation = UUID.randomUUID();
        for (int sequence : new int[] {3, 1, 3, 2}) {
            var body = """
                    {"eventId":"%s","orderId":"%s","sequence":%d,"schemaVersion":1,
                     "type":"TransferCreated","source":"transfer-service","occurredAt":"2026-12-14T00:00:00Z",
                     "correlationId":"%s","payload":{"orderId":"%s","correlationId":"%s","status":"CREATED"}}
                    """.formatted(new UUID(0, sequence), order, sequence, correlation, order, correlation);
            consumer.accept(body.getBytes(StandardCharsets.UTF_8));
            consumer.accept(body.replace("transfer-service", "other").getBytes(StandardCharsets.UTF_8));
        }
        assertThat(jdbc.queryForList(
                "SELECT event_sequence FROM audit_event WHERE resource_ref = ? ORDER BY event_sequence",
                Long.class, order.toString()))
                .containsExactly(1L, 2L, 3L);
        assertThatThrownBy(() -> jdbc.update("DELETE FROM audit_event"))
                .isInstanceOf(org.springframework.dao.DataAccessException.class);
    }

    /** C2 (RNF-41): resource_ref keeps the order id, and no account id from the payload is stored. */
    @Test
    void transferEventsNeverStoreAccountIds() {
        var order = UUID.randomUUID();
        var correlation = UUID.randomUUID();
        var body = """
                {"eventId":"%s","orderId":"%s","sequence":1,"schemaVersion":1,
                 "type":"TransferCreated","source":"transfer-service","occurredAt":"2026-12-16T00:00:00Z",
                 "correlationId":"%s","payload":{"orderId":"%s","correlationId":"%s","status":"CREATED",
                 "sourceAccountId":"A-0001"}}
                """.formatted(UUID.randomUUID(), order, correlation, order, correlation);
        consumer.accept(body.getBytes(StandardCharsets.UTF_8));

        var row = jdbc.queryForMap("SELECT * FROM audit_event WHERE resource_ref = ?", order.toString());
        assertThat(row.values()).noneMatch(value -> value != null && value.toString().contains("A-0001"));
    }
}
