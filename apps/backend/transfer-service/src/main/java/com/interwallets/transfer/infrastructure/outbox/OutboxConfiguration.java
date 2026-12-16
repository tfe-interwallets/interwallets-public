package com.interwallets.transfer.infrastructure.outbox;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;

@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(name = "app.outbox.enabled", havingValue = "true")
@EnableConfigurationProperties(OutboxPolicy.class)
@Import({OutboxQueue.class, TransferEventSender.class, OutboxPublisher.class})
class OutboxConfiguration {

    // Keep verification independent from synchronous broker waits.
    @Bean
    ThreadPoolTaskScheduler taskScheduler() {
        ThreadPoolTaskScheduler scheduler = new ThreadPoolTaskScheduler();
        scheduler.setThreadNamePrefix("transfer-scheduling-");
        return scheduler;
    }

    @Bean
    ThreadPoolTaskScheduler outboxScheduler() {
        ThreadPoolTaskScheduler scheduler = new ThreadPoolTaskScheduler();
        scheduler.setThreadNamePrefix("transfer-outbox-");
        return scheduler;
    }
}
