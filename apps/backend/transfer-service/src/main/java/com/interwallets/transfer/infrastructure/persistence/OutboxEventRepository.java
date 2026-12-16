package com.interwallets.transfer.infrastructure.persistence;

import com.interwallets.transfer.domain.OutboxEvent;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface OutboxEventRepository extends JpaRepository<OutboxEvent, UUID> {

    // Legacy orders may predate the first outbox event.
    @Query("select coalesce(max(e.sequence), 0) from OutboxEvent e where e.aggregateId = :orderId")
    long lastSequence(UUID orderId);
}
