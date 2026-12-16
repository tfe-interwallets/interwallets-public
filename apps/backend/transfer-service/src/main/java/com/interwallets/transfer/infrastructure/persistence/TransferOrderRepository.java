package com.interwallets.transfer.infrastructure.persistence;

import com.interwallets.transfer.domain.TransferOrder;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface TransferOrderRepository extends JpaRepository<TransferOrder, UUID> {

    Optional<TransferOrder> findByIdAndUserSub(UUID id, String userSub);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from TransferOrder o where o.id = :id")
    TransferOrder lockOrder(UUID id);

    @Query("""
            select o.id from TransferOrder o
            where o.nextCheckAt <= :now and (o.checkReservedUntil is null or o.checkReservedUntil <= :now)
            order by o.nextCheckAt, o.id
            """)
    List<UUID> dueAt(Instant now, Pageable limit);

    List<TransferOrder> findByUserSubOrderByCreatedAtDescIdDesc(String userSub);
}
