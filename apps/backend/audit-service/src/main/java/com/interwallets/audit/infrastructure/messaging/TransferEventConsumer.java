package com.interwallets.audit.infrastructure.messaging;

import com.interwallets.audit.infrastructure.persistence.TransferAuditStore;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Set;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Component
public class TransferEventConsumer {
    private static final Logger LOG = LoggerFactory.getLogger(TransferEventConsumer.class);
    private static final Set<String> TYPES = Set.of("TransferCreated", "TransferDebited", "TransferCompleted",
            "TransferPendingVerification", "TransferCompensationStarted", "TransferCompensated", "TransferRejected",
            "TransferPermissionRequired", "TransferReconfirmationRequired");
    private static final Set<String> STATES = Set.of("CREATED", "DEBITED", "COMPLETED",
            "PENDING_VERIFICATION", "COMPENSATING", "REJECTED");
    private final JsonMapper json;
    private final TransferAuditStore store;

    public TransferEventConsumer(JsonMapper json, TransferAuditStore store) {
        this.json = json;
        this.store = store;
    }

    private record Event(UUID eventId, UUID orderId, long sequence, String type, int schemaVersion,
            Instant occurredAt, String source, UUID correlationId, JsonNode payload) {
    }

    public void accept(byte[] value) {
        accept(value, null, false);
    }

    public void receive(byte[] value, byte[] key) {
        accept(value, key, true);
    }

    private void accept(byte[] value, byte[] key, boolean enforceKey) {
        Event event;
        String outcome;
        try {
            event = json.readValue(value, Event.class);
            String id = event.orderId().toString();
            outcome = event.payload().required("status").asString();
            if (event.eventId() == null || event.occurredAt() == null || event.schemaVersion() != 1
                    || event.sequence() < 1 || !"transfer-service".equals(event.source())
                    || !TYPES.contains(event.type()) || !STATES.contains(outcome)
                    || !id.equals(event.payload().required("orderId").asString())
                    || !event.correlationId().toString().equals(event.payload().required("correlationId").asString())
                    || (enforceKey && (key == null || !id.equals(new String(key, StandardCharsets.UTF_8))))) {
                throw new IllegalArgumentException();
            }
        } catch (RuntimeException invalid) {
            LOG.warn("Discarding malformed transfer event");
            return;
        }
        // Propagate database failures to Kafka so the offset cannot advance on failed persistence.
        if (!store.append(event.eventId(), event.orderId(), event.sequence(), event.occurredAt(),
                event.correlationId(), event.type(), outcome, digest(value))) {
            LOG.warn("Conflicting transfer event id or sequence, eventId={}", event.eventId());
        }
    }

    private String digest(byte[] value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }
}
