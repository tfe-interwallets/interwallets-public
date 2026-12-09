package com.interwallets.transfer.infrastructure.outbox;

import com.interwallets.transfer.infrastructure.persistence.OutboxEventRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Scheduled outbox publisher placeholder.
 *
 * <p>TODO: read unpublished rows in {@code created_at} order, publish them to the Kafka topic
 * {@code transfer.events} (binding {@code transferEvents-out-0}) and set {@code published_at}
 * in the same transaction. Claiming and retry/backoff policies are pending.</p>
 */
@Component
public class OutboxPublisher {

    private static final Logger log = LoggerFactory.getLogger(OutboxPublisher.class);

    private final OutboxEventRepository outboxEventRepository;

    public OutboxPublisher(OutboxEventRepository outboxEventRepository) {
        this.outboxEventRepository = outboxEventRepository;
    }

    @Scheduled(fixedDelayString = "${app.outbox.poll-interval-ms:5000}")
    public void publishPendingEvents() {
        long pending = outboxEventRepository.count();
        log.debug("TODO: publish pending outbox events; current row count={}", pending);
    }
}
