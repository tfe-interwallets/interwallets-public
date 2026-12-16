package com.interwallets.transfer.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.interwallets.transfer.application.TransferRegistrationService.Registration;
import com.interwallets.transfer.domain.IdempotencyKey;
import com.interwallets.transfer.domain.LegStatus;
import com.interwallets.transfer.domain.LegType;
import com.interwallets.transfer.domain.OutboxEvent;
import com.interwallets.transfer.domain.TransferLeg;
import com.interwallets.transfer.domain.TransferStatus;
import com.interwallets.transfer.infrastructure.persistence.IdempotencyRecordRepository;
import com.interwallets.transfer.infrastructure.persistence.OutboxEventRepository;
import com.interwallets.transfer.infrastructure.persistence.TransferLegRepository;
import com.interwallets.transfer.infrastructure.persistence.TransferOrderRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

@SpringBootTest(properties = {
        "eureka.client.enabled=false",
        "spring.cloud.function.definition=",
        "app.transfer.mock-enabled=false"
})
@Testcontainers(disabledWithoutDocker = true)
class TransferRegistrationTests {

    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17-alpine");

    @DynamicPropertySource
    static void datasourceProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Autowired
    private TransferRegistrationService service;

    @Autowired
    private TransferOrderRepository orders;

    @Autowired
    private TransferLegRepository legs;

    @Autowired
    private OutboxEventRepository outbox;

    @Autowired
    private IdempotencyRecordRepository keys;

    @Autowired
    private JdbcTemplate jdbc;

    private final UUID key = UUID.randomUUID();
    private final UUID source = UUID.randomUUID();
    private final UUID destination = UUID.randomUUID();
    private final String subject = "wallet-user:" + UUID.randomUUID();

    @Test
    void commitsOrderLegsKeyAndJsonEventTogether() {
        RegisterTransfer command = command(subject, 10001);
        Registration result = service.register(command);
        UUID id = result.order().getId();

        assertThat(result.created()).isTrue();
        var order = orders.findByIdAndUserSub(id, subject).orElseThrow();
        assertThat(order.getStatus()).isEqualTo(TransferStatus.CREATED);
        assertThat(order.getAmount()).isEqualByComparingTo("100.01");
        assertThat(order.getCurrency()).isEqualTo("USD");
        assertThat(order.getSourceAccountId()).isEqualTo(source);
        assertThat(order.getDestAccountId()).isEqualTo(destination);
        assertThat(keys.findById(new IdempotencyKey(subject, key.toString())).orElseThrow().getOrderId())
                .isEqualTo(id);

        List<TransferLeg> stages = legs.findByOrderId(id);
        assertThat(stages).extracting(TransferLeg::getType).containsExactlyInAnyOrder(LegType.DEBIT, LegType.CREDIT);
        assertThat(stages).extracting(TransferLeg::getId).doesNotHaveDuplicates();
        assertThat(stages).allMatch(stage -> stage.getStatus() == LegStatus.PENDING);

        String correlation = jdbc.queryForObject("""
                SELECT payload ->> 'correlationId' FROM outbox_event
                WHERE aggregate_id = ? AND type = 'TransferCreated' AND event_sequence = 1
                  AND published_at IS NULL AND jsonb_typeof(payload) = 'object'
                """, String.class, id);
        assertThat(correlation).isEqualTo(command.correlationId().toString());
    }

    @Test
    void simultaneousRetriesReturnOneOrderAndOneEvent() throws Exception {
        int clients = 8;
        CyclicBarrier start = new CyclicBarrier(clients);
        List<Future<Registration>> requests = new ArrayList<>();
        List<Registration> results = new ArrayList<>();

        try (var executor = Executors.newFixedThreadPool(clients)) {
            for (int i = 0; i < clients; i++) {
                requests.add(executor.submit(() -> {
                    start.await(10, TimeUnit.SECONDS);
                    return service.register(command(subject, 10000));
                }));
            }
            for (var request : requests) {
                results.add(request.get(30, TimeUnit.SECONDS));
            }
        }

        UUID id = results.getFirst().order().getId();
        assertThat(results).filteredOn(Registration::created).hasSize(1);
        assertThat(results).allMatch(result -> result.order().getId().equals(id));
        assertThat(orders.findByUserSubOrderByCreatedAtDescIdDesc(subject)).hasSize(1);
        assertThat(legs.findByOrderId(id)).hasSize(2);
        assertThat(outbox.findAll()).filteredOn(event -> event.getAggregateId().equals(id)).hasSize(1);
    }

    @Test
    void changedAmountConflictsButAnotherSubjectCanReuseTheKey() {
        UUID id = service.register(command(subject, 10000)).order().getId();
        assertThatThrownBy(() -> service.register(command(subject, 10001)))
                .isInstanceOf(IdempotencyConflictException.class);
        assertThat(service.register(command(subject, 10000)).order().getId()).isEqualTo(id);
        assertThat(orders.findByUserSubOrderByCreatedAtDescIdDesc(subject)).hasSize(1);

        String other = subject.toUpperCase(Locale.ROOT);
        assertThat(orders.findByIdAndUserSub(id, other)).isEmpty();
        assertThat(service.register(command(other, 10000)).order().getId()).isNotEqualTo(id);
    }

    @Test
    void allowsOneCompensationAndRejectsDuplicateEventSequences() {
        var order = service.register(command(subject, 10000)).order();
        UUID id = order.getId();

        legs.saveAndFlush(TransferLeg.pending(id, LegType.COMPENSATION));
        assertThatThrownBy(() -> legs.saveAndFlush(TransferLeg.pending(id, LegType.COMPENSATION)))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("uk_transfer_leg_order_type");
        assertThat(legs.findByOrderId(id)).hasSize(3);

        OutboxEvent duplicate = OutboxEvent.transferCreated(id, order.getCreatedAt(), "{}");
        assertThatThrownBy(() -> outbox.saveAndFlush(duplicate))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("uk_outbox_aggregate_sequence");
    }

    @Test
    void failedOutboxInsertRollsBackEverythingAndReleasesTheKey() {
        long orderCount = orders.count();
        long legCount = legs.count();
        long eventCount = outbox.count();
        RegisterTransfer command = command(subject, 10000);

        // NOT VALID leaves previous events alone while rejecting new inserts in this container.
        jdbc.execute("ALTER TABLE outbox_event ADD CONSTRAINT fail_insert CHECK (false) NOT VALID");
        try {
            assertThatThrownBy(() -> service.register(command))
                    .isInstanceOf(DataIntegrityViolationException.class)
                    .hasMessageContaining("fail_insert");
        } finally {
            jdbc.execute("ALTER TABLE outbox_event DROP CONSTRAINT fail_insert");
        }

        assertThat(orders.count()).isEqualTo(orderCount);
        assertThat(legs.count()).isEqualTo(legCount);
        assertThat(outbox.count()).isEqualTo(eventCount);
        assertThat(keys.existsById(new IdempotencyKey(subject, key.toString()))).isFalse();
        assertThat(service.register(command).created()).isTrue();
    }

    private RegisterTransfer command(String user, long cents) {
        return new RegisterTransfer(user, key, source, destination, cents, "USD", UUID.randomUUID());
    }
}
