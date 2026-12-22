package com.interwallets.consent.infrastructure.audit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.charset.StandardCharsets;
import java.sql.ResultSet;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.cloud.stream.function.StreamBridge;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.messaging.Message;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;
import tools.jackson.databind.json.JsonMapper;

class ConsentAuditPublisherTests {

    private static final Instant OCCURRED_AT = Instant.parse("2026-12-20T12:34:56Z");
    private static final UUID EVENT_ID = UUID.fromString("f1e5d620-b3b7-4af0-9560-6a66f6bf8c52");
    private static final UUID LINK_ID = UUID.fromString("694b3b0f-1fc8-46ae-a07c-29a4f20f85d5");
    private static final String DELIVERY_INSERT = "INSERT INTO consent_audit_delivery (event_id) VALUES (?)";

    private final JdbcTemplate jdbc = mock(JdbcTemplate.class);
    private final PlatformTransactionManager transactions = mock(PlatformTransactionManager.class);
    private final StreamBridge bridge = mock(StreamBridge.class);
    private final ResultSet row = mock(ResultSet.class);
    private final ConsentAuditPublisher publisher =
            new ConsentAuditPublisher(jdbc, transactions, bridge, JsonMapper.builder().build());

    @BeforeEach
    void startTransaction() {
        when(transactions.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
    }

    @Test
    void doesNothingWhenThereAreNoPendingEvents() {
        when(jdbc.query(anyString(), org.mockito.ArgumentMatchers.<RowMapper<Object>>any()))
                .thenReturn(List.of());

        publisher.publish();

        verify(bridge, never()).send(anyString(), any());
    }

    @Test
    void publishesTheEventAndRecordsItsDelivery() throws Exception {
        pendingEvent();
        when(bridge.send(eq("auditEvents-out-0"), any(Message.class))).thenReturn(true);

        publisher.publish();

        var message = org.mockito.ArgumentCaptor.forClass(Message.class);
        verify(bridge).send(eq("auditEvents-out-0"), message.capture());
        assertThat(new String((byte[]) message.getValue().getPayload(), StandardCharsets.UTF_8))
                .contains(EVENT_ID.toString(), "subject-1", "consent.link.sim-a.READ", "link:" + LINK_ID);
        assertThat(message.getValue().getHeaders().get("auditKey"))
                .isEqualTo(("link:" + LINK_ID).getBytes(StandardCharsets.UTF_8));
        verify(jdbc).update(DELIVERY_INSERT, EVENT_ID);
    }

    @Test
    void retriesWhenTheBindingRejectsTheEventWithoutRecordingDelivery() throws Exception {
        pendingEvent();
        when(bridge.send(eq("auditEvents-out-0"), any(Message.class))).thenReturn(false);

        publisher.publish();

        verify(bridge).send(eq("auditEvents-out-0"), any(Message.class));
        verify(jdbc, never()).update(DELIVERY_INSERT, EVENT_ID);
    }

    @Test
    void defersDeliveryWhenReadingThePendingEventFails() {
        when(jdbc.query(anyString(), org.mockito.ArgumentMatchers.<RowMapper<Object>>any()))
                .thenThrow(new IllegalStateException("database unavailable"));

        publisher.publish();

        verify(bridge, never()).send(anyString(), any());
    }

    private void pendingEvent() throws Exception {
        when(row.getObject("id", UUID.class)).thenReturn(EVENT_ID);
        when(row.getTimestamp("occurred_at")).thenReturn(Timestamp.from(OCCURRED_AT));
        when(row.getString("id")).thenReturn(EVENT_ID.toString());
        when(row.getString("actor_sub")).thenReturn("subject-1");
        when(row.getString("action")).thenReturn("consent.link.sim-a.READ");
        when(row.getString("link_id")).thenReturn(LINK_ID.toString());
        when(row.getString("outcome")).thenReturn("created");
        when(jdbc.query(anyString(), org.mockito.ArgumentMatchers.<RowMapper<Object>>any()))
                .thenAnswer(invocation -> {
                    RowMapper<Object> mapper = invocation.getArgument(1);
                    return List.of(mapper.mapRow(row, 0));
                });
    }
}
