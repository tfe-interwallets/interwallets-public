package com.interwallets.transfer.infrastructure.persistence;

import com.interwallets.transfer.domain.LegType;
import com.interwallets.transfer.domain.TransferLeg;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

public interface TransferLegRepository extends JpaRepository<TransferLeg, UUID> {

    List<TransferLeg> findByOrderId(UUID orderId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<TransferLeg> findByOrderIdAndType(UUID orderId, LegType type);
}
