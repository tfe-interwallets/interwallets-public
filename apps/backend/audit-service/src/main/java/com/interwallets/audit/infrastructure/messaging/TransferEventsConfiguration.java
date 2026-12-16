package com.interwallets.audit.infrastructure.messaging;

import java.util.function.Consumer;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.Message;

@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(name = "app.transfer.integrated", havingValue = "true")
public class TransferEventsConfiguration {
    @Bean
    Consumer<Message<byte[]>> transferEvents(TransferEventConsumer consumer) {
        return message -> consumer.receive(message.getPayload(),
                message.getHeaders().get(KafkaHeaders.RECEIVED_KEY, byte[].class));
    }
}
