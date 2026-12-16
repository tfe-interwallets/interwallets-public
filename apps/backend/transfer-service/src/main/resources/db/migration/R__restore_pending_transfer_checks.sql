-- Runs after the versioned migrations on both the standalone and integrated schemas.
-- Restore only a known, previously attempted leg. Never infer a new payment from missing data.
UPDATE transfer_order o
SET next_check_at = o.updated_at
WHERE o.status = 'PENDING_VERIFICATION'
  AND o.next_check_at IS NULL
  AND EXISTS (
      SELECT 1
      FROM transfer_leg l
      WHERE l.order_id = o.id
        AND l.type = o.pending_leg
        AND (l.status = 'UNKNOWN' OR (l.type = 'COMPENSATION' AND l.status = 'FAILED'))
  );
