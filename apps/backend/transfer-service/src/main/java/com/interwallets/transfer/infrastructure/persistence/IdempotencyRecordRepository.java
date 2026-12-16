package com.interwallets.transfer.infrastructure.persistence;

import com.interwallets.transfer.domain.IdempotencyKey;
import com.interwallets.transfer.domain.IdempotencyRecord;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface IdempotencyRecordRepository extends JpaRepository<IdempotencyRecord, IdempotencyKey> {

    /** Wait for a concurrent registration without aborting the transaction on duplicate keys. */
    @Modifying
    @Query(value = """
            INSERT INTO idempotency_record (user_sub, idem_key, request_hash, order_id)
            VALUES (:userSub, :key, :hash, :orderId)
            ON CONFLICT (user_sub, idem_key) DO NOTHING
            """, nativeQuery = true)
    int claim(String userSub, String key, String hash, UUID orderId);
}
