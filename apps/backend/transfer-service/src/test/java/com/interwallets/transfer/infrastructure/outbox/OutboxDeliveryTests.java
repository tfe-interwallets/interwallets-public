package com.interwallets.transfer.infrastructure.outbox;

import static org.assertj.core.api.Assertions.assertThat;

import com.interwallets.transfer.TransferServiceApplication;
import com.interwallets.transfer.domain.OutboxEvent;
import com.interwallets.transfer.infrastructure.persistence.OutboxEventRepository;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.Test;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.kafka.KafkaContainer;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Testcontainers(disabledWithoutDocker = true)
class OutboxDeliveryTests {

    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17-alpine");

    @Container
    static final KafkaContainer KAFKA = new KafkaContainer("apache/kafka:4.0.0");

    private static final String TOPIC = "transfer.events";
    private final JsonMapper json = JsonMapper.builder().build();
    private final UUID correlationId = UUID.randomUUID();

    @Test
    void deliversInOrderAndReplaysTheSameIdentityAfterRestart() throws Exception {
        UUID order = UUID.randomUUID();
        UUID firstId;
        try (var first = start()) {
            var repository = first.getBean(OutboxEventRepository.class);
            var queue = first.getBean(OutboxQueue.class);
            firstId = seed(repository, order, "TransferCreated", "TransferDebited",
                    "TransferPendingVerification", "TransferCompensationStarted",
                    "TransferCompensated", "TransferRejected");

            OutboxDelivery claimed = raceForFirstEvent(queue);
            assertThat(claimed.id()).isEqualTo(firstId);
            first.getBean(TransferEventSender.class).send(claimed);
            // Stop after the broker accepted the record but before committing published_at.
            assertThat(repository.findById(firstId).orElseThrow().getPublishedAt()).isNull();
            assertThat(queue.claim()).isEmpty();
        }

        try (var restarted = start(); var consumer = consumer()) {
            var repository = restarted.getBean(OutboxEventRepository.class);
            var publisher = restarted.getBean(OutboxPublisher.class);
            var jdbc = restarted.getBean(JdbcTemplate.class);
            expire(jdbc, firstId);
            for (int i = 0; i < 6; i++) {
                publisher.publishPendingEvents();
            }
            assertThat(repository.findAll()).allMatch(event -> event.getPublishedAt() != null);

            List<JsonNode> records = receive(consumer, order, 6);
            assertThat(records.getFirst()).isEqualTo(records.get(1));
            assertThat(records.getFirst().required("eventId").asString()).isEqualTo(firstId.toString());
            assertThat(records).extracting(node -> node.required("sequence").asLong())
                    .containsExactly(1L, 1L, 2L, 3L, 4L, 5L, 6L);
            assertThat(records).extracting(node -> node.required("type").asString())
                    .containsExactly("TransferCreated", "TransferCreated", "TransferDebited",
                            "TransferPendingVerification", "TransferCompensationStarted",
                            "TransferCompensated", "TransferRejected");

            verifyBrokerRecovery(repository, publisher, jdbc, consumer);
        }
    }

    private void verifyBrokerRecovery(OutboxEventRepository repository, OutboxPublisher publisher,
            JdbcTemplate jdbc, KafkaConsumer<String, String> consumer) {
        UUID order = UUID.randomUUID();
        UUID id = seed(repository, order, "TransferCreated", "TransferDebited", "TransferCompleted");

        KAFKA.getDockerClient().pauseContainerCmd(KAFKA.getContainerId()).exec();
        try {
            publisher.publishPendingEvents();
        } finally {
            KAFKA.getDockerClient().unpauseContainerCmd(KAFKA.getContainerId()).exec();
        }

        assertThat(repository.findById(id).orElseThrow().getPublishedAt()).isNull();
        assertThat(jdbc.queryForObject("SELECT failures FROM outbox_event WHERE id = ?", Integer.class, id))
                .isOne();
        publisher.publishPendingEvents();
        assertThat(repository.findAll()).filteredOn(event -> event.getPublishedAt() == null).hasSize(3);
        expire(jdbc, id);
        for (int i = 0; i < 3; i++) {
            publisher.publishPendingEvents();
        }
        assertThat(repository.findAll()).allMatch(event -> event.getPublishedAt() != null);
        var recovered = receive(consumer, order, 3);
        assertThat(recovered.stream().distinct().map(node -> node.required("type").asString()))
                .containsExactly("TransferCreated", "TransferDebited", "TransferCompleted");
    }

    private OutboxDelivery raceForFirstEvent(OutboxQueue queue) throws Exception {
        CyclicBarrier barrier = new CyclicBarrier(2);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var left = pool.submit(() -> {
                barrier.await(10, TimeUnit.SECONDS);
                return queue.claim();
            });
            var right = pool.submit(() -> {
                barrier.await(10, TimeUnit.SECONDS);
                return queue.claim();
            });
            var claimed = new ArrayList<>(left.get(15, TimeUnit.SECONDS));
            claimed.addAll(right.get(15, TimeUnit.SECONDS));
            assertThat(claimed).hasSize(1);
            return claimed.getFirst();
        }
    }

    private UUID seed(OutboxEventRepository repository, UUID order, String... types) {
        String payload = json.writeValueAsString(Map.of("orderId", order, "correlationId", correlationId));
        List<OutboxEvent> events = new ArrayList<>();
        for (int i = 0; i < types.length; i++) {
            events.add(OutboxEvent.of(order, types[i], i + 1, Instant.now().minusSeconds(1), payload));
        }
        return repository.saveAllAndFlush(events).getFirst().getId();
    }

    private static void expire(JdbcTemplate jdbc, UUID id) {
        jdbc.update("UPDATE outbox_event SET available_at = now() - interval '1 second' WHERE id = ?", id);
    }

    private KafkaConsumer<String, String> consumer() {
        var consumer = new KafkaConsumer<String, String>(Map.of(
                ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, KAFKA.getBootstrapServers(),
                ConsumerConfig.GROUP_ID_CONFIG, UUID.randomUUID().toString(),
                ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest",
                ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, false),
                new StringDeserializer(), new StringDeserializer());
        consumer.subscribe(List.of(TOPIC));
        return consumer;
    }

    private List<JsonNode> receive(KafkaConsumer<String, String> consumer, UUID order, int expectedEvents) {
        List<JsonNode> records = new ArrayList<>();
        var identities = new HashSet<String>();
        Instant deadline = Instant.now().plusSeconds(25);
        while (identities.size() < expectedEvents && Instant.now().isBefore(deadline)) {
            for (var record : consumer.poll(Duration.ofMillis(500))) {
                assertThat(record.key()).isEqualTo(order.toString());
                JsonNode body = json.readTree(record.value());
                assertThat(body.required("orderId").asString()).isEqualTo(record.key());
                assertThat(body.required("correlationId").asString()).isEqualTo(correlationId.toString());
                assertThat(body.required("source").asString()).isEqualTo("transfer-service");
                assertThat(body.required("schemaVersion").asInt()).isOne();
                identities.add(body.required("eventId").asString());
                records.add(body);
            }
        }
        assertThat(identities).hasSize(expectedEvents);
        return records;
    }

    private ConfigurableApplicationContext start() {
        return new SpringApplicationBuilder(TransferServiceApplication.class)
                .run("--server.port=0", "--server.address=127.0.0.1", "--eureka.client.enabled=false",
                        "--spring.datasource.url=" + POSTGRES.getJdbcUrl(),
                        "--spring.datasource.username=" + POSTGRES.getUsername(),
                        "--spring.datasource.password=" + POSTGRES.getPassword(),
                        "--spring.cloud.stream.kafka.binder.brokers=" + KAFKA.getBootstrapServers(),
                        "--app.outbox.enabled=true", "--app.outbox.poll-interval-ms=3600000",
                        "--app.outbox.initial-delay=1m", "--app.outbox.lease=5m");
    }
}
