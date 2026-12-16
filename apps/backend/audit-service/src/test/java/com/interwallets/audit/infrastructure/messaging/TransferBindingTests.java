package com.interwallets.audit.infrastructure.messaging;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.support.MessageBuilder;

class TransferBindingTests {
    @Test
    void deliversReceivedOrderKeyToTheValidator() {
        var consumer = mock(TransferEventConsumer.class);
        byte[] key = UUID.randomUUID().toString().getBytes(StandardCharsets.UTF_8);
        byte[] value = "{}".getBytes(StandardCharsets.UTF_8);
        var message = MessageBuilder.withPayload(value).setHeader(KafkaHeaders.RECEIVED_KEY, key).build();

        new TransferEventsConfiguration().transferEvents(consumer).accept(message);

        verify(consumer).receive(value, key);
    }
}
