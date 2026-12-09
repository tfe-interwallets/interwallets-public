package com.interwallets.audit.infrastructure.messaging;

import java.util.function.Consumer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Kafka consumer stub for {@code audit.events}.
 *
 * <p>The binding is always declared in {@code application.yml} ({@code auditEvents-in-0}), but
 * the consumer bean is only registered when {@code KAFKA_FUNCTIONS=auditEvents}. This keeps the
 * skeleton startable without a Kafka broker. Hash-chain append and masking are TODO.</p>
 */
@Configuration
@ConditionalOnProperty(name = "spring.cloud.function.definition", havingValue = "auditEvents")
public class AuditEventsConfiguration {

    private static final Logger log = LoggerFactory.getLogger(AuditEventsConfiguration.class);

    @Bean
    Consumer<AuditEventPayload> auditEvents() {
        return event -> log.info("TODO: append audit event {} for action {} (outcome {})",
                event.traceId(), event.action(), event.outcome());
    }
}
