package com.interwallets.transfer.infrastructure.outbox;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

public class OutboxPublisher {

    private static final Logger log = LoggerFactory.getLogger(OutboxPublisher.class);

    private final OutboxQueue queue;
    private final TransferEventSender sender;

    OutboxPublisher(OutboxQueue queue, TransferEventSender sender) {
        this.queue = queue;
        this.sender = sender;
    }

    @Scheduled(scheduler = "outboxScheduler", fixedDelayString = "${app.outbox.poll-interval-ms}",
            initialDelayString = "${app.outbox.poll-interval-ms}")
    @Transactional(propagation = Propagation.NEVER)
    public void publishPendingEvents() {
        for (OutboxDelivery event : queue.claim()) {
            if (!queue.renew(event)) {
                continue;
            }
            try {
                sender.send(event);
            } catch (RuntimeException ex) {
                queue.retry(event);
                log.warn("Event {} deferred after send failure ({})", event.id(), ex.getClass().getSimpleName());
                continue;
            }

            // If this commit fails, a later lease will replay the original event ID.
            if (!queue.acknowledge(event)) {
                log.warn("Event {} acknowledged after its lease was replaced", event.id());
            }
        }
    }
}
