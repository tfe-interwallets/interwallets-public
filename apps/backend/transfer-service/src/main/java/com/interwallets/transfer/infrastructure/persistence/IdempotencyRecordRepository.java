package com.interwallets.transfer.infrastructure.persistence;

import com.interwallets.transfer.domain.IdempotencyKey;
import com.interwallets.transfer.domain.IdempotencyRecord;
import org.springframework.data.jpa.repository.JpaRepository;

public interface IdempotencyRecordRepository extends JpaRepository<IdempotencyRecord, IdempotencyKey> {
}
