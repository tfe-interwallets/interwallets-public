package com.interwallets.gateway;

import jakarta.annotation.PreDestroy;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.Producer;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.serialization.StringSerializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** A bounded, asynchronous copy. The local access log remains available when Kafka is down. */
@Component
@ConditionalOnProperty(name = "app.gateway.audit-archive", havingValue = "true")
final class GatewayAuditArchive {
    private static final Logger LOG = LoggerFactory.getLogger(GatewayAuditArchive.class);
    static final String TOPIC = "gateway.access";
    private final Producer<String, String> producer;
    private final ThreadPoolExecutor worker = new ThreadPoolExecutor(1, 1, 0, TimeUnit.SECONDS,
            new ArrayBlockingQueue<>(1024), Thread.ofPlatform().name("gateway-audit").daemon().factory());

    @Autowired
    GatewayAuditArchive(@Value("${KAFKA_BROKERS}") String brokers,
            @Value("${IW_BROKER_GATEWAY}") String password) {
        this(new KafkaProducer<>(settings(brokers, password), new StringSerializer(), new StringSerializer()));
    }

    GatewayAuditArchive(Producer<String, String> producer) {
        this.producer = producer;
    }

    private static Map<String, Object> settings(String brokers, String password) {
        if (!password.matches("[A-Za-z0-9_-]{32,128}")) {
            throw new IllegalArgumentException("Invalid gateway broker credential");
        }
        return Map.of("bootstrap.servers", brokers, "security.protocol", "SASL_SSL",
                "sasl.mechanism", "PLAIN", "sasl.jaas.config",
                "org.apache.kafka.common.security.plain.PlainLoginModule required username=\"gateway\" password=\""
                        + password + "\";",
                "acks", "all", "enable.idempotence", true, "max.block.ms", 2000,
                "request.timeout.ms", 5000, "delivery.timeout.ms", 15000);
    }

    void submit(String event) {
        try {
            worker.execute(() -> {
                try {
                    producer.send(new ProducerRecord<>(TOPIC, event), (metadata, failure) -> {
                        if (failure != null) {
                            LOG.warn("Access audit delivery failed ({})", failure.getClass().getSimpleName());
                        }
                    });
                } catch (RuntimeException failure) {
                    LOG.warn("Access audit submission failed ({})", failure.getClass().getSimpleName());
                }
            });
        } catch (RejectedExecutionException full) {
            LOG.warn("Access audit archive queue unavailable");
        }
    }

    @PreDestroy
    void close() {
        worker.shutdown();
        try {
            if (!worker.awaitTermination(3, TimeUnit.SECONDS)) {
                worker.shutdownNow();
            }
        } catch (InterruptedException interrupted) {
            worker.shutdownNow();
            Thread.currentThread().interrupt();
        } finally {
            producer.close(Duration.ofSeconds(5));
        }
    }
}
