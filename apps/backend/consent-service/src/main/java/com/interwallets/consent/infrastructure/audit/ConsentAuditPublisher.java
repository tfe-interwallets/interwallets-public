package com.interwallets.consent.infrastructure.audit;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.cloud.stream.function.StreamBridge;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.json.JsonMapper;

@Component
@EnableScheduling
@ConditionalOnProperty(name = "app.consent.audit-publish", havingValue = "true")
public class ConsentAuditPublisher {
    private static final Logger LOG = LoggerFactory.getLogger(ConsentAuditPublisher.class);
    private final JdbcTemplate jdbc;
    private final TransactionTemplate tx;
    private final StreamBridge bridge;
    private final JsonMapper json;

    public ConsentAuditPublisher(JdbcTemplate jdbc, PlatformTransactionManager manager, StreamBridge bridge,
            JsonMapper json) {
        this.jdbc = jdbc;
        this.tx = new TransactionTemplate(manager);
        this.bridge = bridge;
        this.json = json;
    }

    @Scheduled(fixedDelayString = "${app.consent.audit-delay:1000}")
    public void publish() {
        try {
            tx.executeWithoutResult(status -> publishNext());
        } catch (RuntimeException failure) {
            LOG.warn("Consent audit delivery deferred ({})", failure.getClass().getSimpleName());
        }
    }

    private void publishNext() {
        var pending = jdbc.query("""
                SELECT e.* FROM consent_audit_event e
                WHERE NOT EXISTS (SELECT 1 FROM consent_audit_delivery d WHERE d.event_id = e.id)
                ORDER BY e.occurred_at, e.id LIMIT 1 FOR UPDATE OF e SKIP LOCKED
                """, (rs, row) -> new Event(rs.getObject("id", UUID.class), rs.getTimestamp("occurred_at").toInstant(),
                        rs.getString("id"), rs.getString("actor_sub"), rs.getString("action"),
                        "link:" + rs.getString("link_id"), rs.getString("outcome")));
        if (pending.isEmpty()) {
            return;
        }
        Event event = pending.getFirst();
        var message = MessageBuilder.withPayload(json.writeValueAsBytes(event))
                .setHeader("auditKey", event.resourceRef().getBytes(StandardCharsets.UTF_8)).build();
        // The synchronous binding waits for Kafka. On rollback the same eventId can be sent again.
        if (!bridge.send("auditEvents-out-0", message)) {
            throw new IllegalStateException("Audit binding rejected event");
        }
        jdbc.update("INSERT INTO consent_audit_delivery (event_id) VALUES (?)", event.eventId());
    }

    private record Event(UUID eventId, Instant occurredAt, String traceId, String actorSub,
            String action, String resourceRef, String outcome) {}
}
