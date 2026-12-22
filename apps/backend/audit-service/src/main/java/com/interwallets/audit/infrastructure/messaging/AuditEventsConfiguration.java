package com.interwallets.audit.infrastructure.messaging;

import com.interwallets.audit.infrastructure.persistence.AuditEventStore;
import java.util.function.Consumer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Kafka consumer for {@code audit.events}.
 *
 * <p>The binding is always declared in {@code application.yml} ({@code auditEvents-in-0}). The
 * consumer bean is created only with {@code app.audit.events-enabled=true}
 * ({@code APP_AUDIT_EVENTS_ENABLED}), the same pattern as {@code app.transfer.integrated}; to bind
 * it, add {@code auditEvents} to {@code KAFKA_FUNCTIONS} (for example
 * {@code transferEvents;auditEvents}). Events are stored with a masked {@code resource_ref}; the
 * hash chain is pending (C5).</p>
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(name = "app.audit.events-enabled", havingValue = "true")
public class AuditEventsConfiguration {

    private static final Logger LOG = LoggerFactory.getLogger(AuditEventsConfiguration.class);

    @Bean
    Consumer<AuditEventPayload> auditEvents(AuditEventStore store) {
        return event -> {
            // Database failures propagate so the Kafka offset does not advance on a failed insert.
            if (!AuditEventStore.isComplete(event)) {
                LOG.warn("Discarding malformed audit event");
                return;
            }
            store.append(event);
        };
    }
}
