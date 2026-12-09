package com.interwallets.transfer.infrastructure.persistence;

import com.interwallets.transfer.domain.TransferLeg;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TransferLegRepository extends JpaRepository<TransferLeg, UUID> {

    List<TransferLeg> findByOrderId(UUID orderId);
}
