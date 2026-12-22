import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.errors.TopicAuthorizationException;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.apache.kafka.common.serialization.StringSerializer;

/** Contract test for a fresh, isolated Compose broker. No application services or existing data. */
public final class KafkaAuthorizationCheck {
    private static final Map<String, String> OWNERS = Map.of(
            "audit.events", "consent", "transfer.events", "transfer", "gateway.access", "gateway");
    private static final List<String> USERS = List.of("audit", "consent", "transfer", "gateway");
    private static final Duration TIMEOUT = Duration.ofSeconds(20);

    private static Properties connection(String user) {
        String secret = System.getenv("IW_BROKER_" + user.toUpperCase(java.util.Locale.ROOT));
        if (secret == null || !secret.matches("[a-f0-9]{32}")) throw new IllegalStateException("Missing fixture");
        Properties config = new Properties();
        config.setProperty("bootstrap.servers", "transfer-kafka:9092");
        config.setProperty("security.protocol", "SASL_SSL");
        config.setProperty("sasl.mechanism", "PLAIN");
        config.setProperty("ssl.truststore.location", "/run/trust.jks");
        config.setProperty("ssl.truststore.password", "changeit");
        config.setProperty("sasl.jaas.config", "org.apache.kafka.common.security.plain.PlainLoginModule required "
                + "username=\"" + user + "\" password=\"" + secret + "\";");
        config.setProperty("client.id", "t12-" + user);
        return config;
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new IllegalStateException(message);
    }

    public static void main(String[] args) throws Exception {
        var props = connection("audit");
        props.setProperty("enable.auto.commit", "false");
        try (var reader = new KafkaConsumer<>(props, new StringDeserializer(), new StringDeserializer())) {
            var partitions = OWNERS.keySet().stream()
                    .flatMap(topic -> reader.partitionsFor(topic, TIMEOUT).stream())
                    .map(p -> new TopicPartition(p.topic(), p.partition())).toList();
            require(partitions.size() == 7, "Unexpected partition count");
            var initial = reader.endOffsets(partitions, TIMEOUT);
            require(initial.values().stream().allMatch(n -> n == 0), "Expected empty test topics");
            for (String user : USERS) {
                var settings = connection(user);
                settings.setProperty("enable.idempotence", "false");
                settings.setProperty("acks", "all");
                settings.setProperty("max.block.ms", "15000");
                try (var producer = new KafkaProducer<>(settings, new StringSerializer(), new StringSerializer())) {
                    for (var entry : OWNERS.entrySet()) {
                        String topic = entry.getKey();
                        if (user.equals(entry.getValue())) continue;
                        try {
                            producer.send(new ProducerRecord<>(topic, 0, "probe", "denied")).get(20, TimeUnit.SECONDS);
                            throw new IllegalStateException("Unexpected write by " + user + " to " + topic);
                        } catch (ExecutionException error) {
                            if (!(error.getCause() instanceof TopicAuthorizationException denied)
                                    || !denied.unauthorizedTopics().contains(topic)) throw error;
                            System.out.println("T-12 denied user=" + user + " topic=" + topic);
                        }
                    }
                }
            }
            require(initial.equals(reader.endOffsets(partitions, TIMEOUT)), "Denied deliveries changed offsets");
            System.out.println("T-12 rejected=9 partitionsUnchanged=7");
            for (var entry : OWNERS.entrySet()) {
                var settings = connection(entry.getValue());
                settings.setProperty("acks", "all");
                try (var producer = new KafkaProducer<>(settings, new StringSerializer(), new StringSerializer())) {
                    var result = producer.send(new ProducerRecord<>(entry.getKey(), 0, "probe", entry.getValue()))
                            .get(20, TimeUnit.SECONDS);
                    require(result.offset() == 0, "Unexpected initial offset");
                }
            }
            reader.assign(partitions);
            reader.seekToBeginning(partitions);
            var seen = new java.util.HashSet<String>();
            long deadline = System.nanoTime() + TIMEOUT.toNanos();
            while (seen.size() < OWNERS.size() && System.nanoTime() < deadline) {
                for (var record : reader.poll(Duration.ofSeconds(1))) {
                    require(OWNERS.get(record.topic()).equals(record.value()) && seen.add(record.topic()),
                            "Unexpected record or duplicate");
                }
            }
            require(seen.equals(OWNERS.keySet()), "Missing authorized delivery");
            var end = reader.endOffsets(partitions, TIMEOUT);
            for (var p : partitions) require(end.get(p) == (p.partition() == 0 ? 1L : 0L), "Unexpected end offset");
            System.out.println("T-12 authorized=3 readBack=3 unexpected=0");
        }
    }
}
