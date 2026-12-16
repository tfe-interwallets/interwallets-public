package com.interwallets.transfer.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.StringDeserializer;
import tools.jackson.databind.json.JsonMapper;

/** Observes the real Kafka output of the restart scenario without relying on the outbox table. */
final class TransferEventProbe {

    private TransferEventProbe() {
    }

    static void assertRecoveredCredit(String brokers, UUID orderId, UUID correlationId) {
        var config = Map.<String, Object>of(
                ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, brokers,
                ConsumerConfig.GROUP_ID_CONFIG, UUID.randomUUID().toString(),
                ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest",
                ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, false);
        var json = JsonMapper.builder().build();
        var types = new ArrayList<String>();
        var ids = new HashSet<UUID>();

        try (var consumer = new KafkaConsumer<>(config, new StringDeserializer(), new StringDeserializer())) {
            consumer.subscribe(List.of("transfer.events"));
            Instant deadline = Instant.now().plusSeconds(25);
            while (types.size() < 4 && Instant.now().isBefore(deadline)) {
                for (var record : consumer.poll(Duration.ofMillis(500))) {
                    var event = json.readTree(record.value());
                    assertThat(record.key()).isEqualTo(orderId.toString());
                    assertThat(event.required("orderId").asString()).isEqualTo(record.key());
                    assertThat(event.required("correlationId").asString()).isEqualTo(correlationId.toString());
                    assertThat(event.required("sequence").asLong()).isEqualTo(types.size() + 1L);
                    ids.add(UUID.fromString(event.required("eventId").asString()));
                    types.add(event.required("type").asString());
                }
            }
        }

        assertThat(ids).hasSize(4);
        assertThat(types).containsExactly("TransferCreated", "TransferDebited",
                "TransferPendingVerification", "TransferCompleted");
    }
}
