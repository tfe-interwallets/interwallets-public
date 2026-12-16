package com.interwallets.transfer.infrastructure.outbox;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.UUID;
import org.springframework.cloud.stream.function.StreamBridge;
import org.springframework.messaging.support.MessageBuilder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** The synchronous Kafka binding returns only after the broker acknowledges the record. */
class TransferEventSender {

    private static final String BINDING = "transferEvents-out-0";

    private final StreamBridge bridge;
    private final JsonMapper json;

    TransferEventSender(StreamBridge bridge, JsonMapper json) {
        this.bridge = bridge;
        this.json = json;
    }

    void send(OutboxDelivery event) {
        JsonNode payload = json.readTree(event.payload());
        Envelope envelope = new Envelope(event.id(), event.orderId(), event.sequence(), event.type(),
                1, event.occurredAt(), "transfer-service", payload.required("correlationId").asString(), payload);
        var message = MessageBuilder.withPayload(json.writeValueAsBytes(envelope))
                .setHeader("transferOrderKey", event.orderId().toString().getBytes(StandardCharsets.UTF_8))
                .build();
        if (!bridge.send(BINDING, message)) {
            throw new IllegalStateException("Transfer event was not accepted by the binding");
        }
    }

    private record Envelope(
            UUID eventId,
            UUID orderId,
            long sequence,
            String type,
            int schemaVersion,
            Instant occurredAt,
            String source,
            String correlationId,
            JsonNode payload) {
    }
}
