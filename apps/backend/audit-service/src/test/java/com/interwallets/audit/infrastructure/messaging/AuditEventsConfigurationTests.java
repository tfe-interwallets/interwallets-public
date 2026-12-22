package com.interwallets.audit.infrastructure.messaging;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.interwallets.audit.infrastructure.persistence.AuditEventStore;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class AuditEventsConfigurationTests {

    @Test
    void delegatesCompleteEventsAndDiscardsMalformedOnes() {
        AuditEventStore store = mock(AuditEventStore.class);
        var consumer = new AuditEventsConfiguration().auditEvents(store);
        var valid = new AuditEventPayload(
                Instant.parse("2026-12-20T12:34:56Z"), "trace-1", UUID.randomUUID(),
                "ACCOUNT_LINKED", "account:A-0001", "SUCCESS");

        consumer.accept(valid);
        consumer.accept(null);

        verify(store).append(valid);
        verify(store, never()).append(null);
    }
}
