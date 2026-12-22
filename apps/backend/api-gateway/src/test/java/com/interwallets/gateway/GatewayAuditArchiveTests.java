package com.interwallets.gateway;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.apache.kafka.clients.producer.MockProducer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.junit.jupiter.api.Test;

class GatewayAuditArchiveTests {
    @Test
    void drainsAcceptedRecordsToTheDedicatedTopicBeforeClosing() {
        var producer = new MockProducer<String, String>(true, null, new StringSerializer(), new StringSerializer());
        var archive = new GatewayAuditArchive(producer);
        archive.submit("access_audit status=401");
        archive.submit("access_audit status=403");
        archive.close();
        var records = producer.history();
        assertEquals(2, records.size());
        assertEquals("gateway.access", records.getFirst().topic());
        assertEquals("access_audit status=401", records.getFirst().value());
        assertEquals("access_audit status=403", records.getLast().value());
        assertDoesNotThrow(() -> archive.submit("access_audit status=403"));
        assertEquals(2, producer.history().size());
    }

    @Test
    void rejectsInvalidBrokerConfigurationBeforeConnecting() {
        assertThrows(IllegalArgumentException.class, () -> new GatewayAuditArchive("localhost:9092", ""));
    }
}
