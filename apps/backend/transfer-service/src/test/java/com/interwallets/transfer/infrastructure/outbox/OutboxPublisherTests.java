package com.interwallets.transfer.infrastructure.outbox;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class OutboxPublisherTests {

    private final OutboxQueue queue = mock(OutboxQueue.class);
    private final TransferEventSender sender = mock(TransferEventSender.class);
    private final OutboxPublisher publisher = new OutboxPublisher(queue, sender);

    @Test
    void skipsAnExpiredLeaseButPublishesTheRestOfTheBatch() {
        var expired = delivery();
        var active = delivery();
        when(queue.claim()).thenReturn(List.of(expired, active));
        when(queue.renew(expired)).thenReturn(false);
        when(queue.renew(active)).thenReturn(true);
        when(queue.acknowledge(active)).thenReturn(true);

        publisher.publishPendingEvents();

        verify(sender, never()).send(expired);
        verify(queue, never()).acknowledge(expired);
        verify(sender).send(active);
        verify(queue).acknowledge(active);
    }

    @Test
    void doesNotRescheduleAnAcknowledgedSendUnderAnotherWorkersLease() {
        var event = delivery();
        when(queue.claim()).thenReturn(List.of(event));
        when(queue.renew(event)).thenReturn(true);
        when(queue.acknowledge(event)).thenReturn(false);

        publisher.publishPendingEvents();

        verify(sender).send(event);
        verify(queue).acknowledge(event);
        verify(queue, never()).retry(event);
    }

    private static OutboxDelivery delivery() {
        return new OutboxDelivery(UUID.randomUUID(), UUID.randomUUID(), 1, "TransferCreated",
                Instant.EPOCH, "{}", UUID.randomUUID(), 0);
    }
}
