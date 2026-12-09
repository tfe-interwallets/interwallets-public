package com.interwallets.audit.infrastructure.persistence;

import com.interwallets.audit.domain.AuditEvent;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * The datasource user is {@code audit_app}, which only has SELECT and INSERT privileges.
 * UPDATE and DELETE are rejected by PostgreSQL, not merely by the application.
 */
public interface AuditEventRepository extends JpaRepository<AuditEvent, UUID> {
}
