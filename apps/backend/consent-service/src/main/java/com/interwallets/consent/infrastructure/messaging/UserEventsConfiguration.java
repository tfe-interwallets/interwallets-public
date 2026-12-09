package com.interwallets.consent.infrastructure.messaging;

import java.util.function.Consumer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Kafka consumer stub for {@code user.events}.
 *
 * <p>The binding is always declared in {@code application.yml} ({@code userDeleted-in-0}), but
 * the consumer bean is only registered when {@code KAFKA_FUNCTIONS=userDeleted}. This keeps the
 * skeleton startable without a Kafka broker. Business behaviour (revoking links and deleting
 * credentials) is a TODO.</p>
 */
@Configuration
@ConditionalOnProperty(name = "spring.cloud.function.definition", havingValue = "userDeleted")
public class UserEventsConfiguration {

    private static final Logger log = LoggerFactory.getLogger(UserEventsConfiguration.class);

    @Bean
    Consumer<UserDeletedEvent> userDeleted() {
        return event -> log.info(
                "TODO: revoke provider links and credentials for deleted user {} (event at {})",
                event.userId(), event.occurredAt());
    }
}
