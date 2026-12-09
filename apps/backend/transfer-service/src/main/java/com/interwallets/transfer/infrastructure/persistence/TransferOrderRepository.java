package com.interwallets.transfer.infrastructure.persistence;

import com.interwallets.transfer.domain.TransferOrder;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TransferOrderRepository extends JpaRepository<TransferOrder, UUID> {

    List<TransferOrder> findByUserId(UUID userId);
}
