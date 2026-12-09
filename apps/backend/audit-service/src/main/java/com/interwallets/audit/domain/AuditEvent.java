package com.interwallets.audit.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/**
 * Append-only audit event. {@code prevHash}/{@code hash} form a hash chain; computing and
 * validating it is a TODO (no business logic in this skeleton).
 */
@Entity
@Table(name = "audit_event")
public class AuditEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "occurred_at", nullable = false)
    private Instant occurredAt;

    @Column(name = "trace_id", length = 64)
    private String traceId;

    /** Keycloak {@code sub} claim; nullable for system-originated events. */
    @Column(name = "user_id")
    private UUID userId;

    @Column(nullable = false, length = 128)
    private String action;

    @Column(name = "resource_ref", length = 256)
    private String resourceRef;

    @Column(nullable = false, length = 32)
    private String outcome;

    @Column(name = "prev_hash", length = 128)
    private String prevHash;

    @Column(nullable = false, length = 128)
    private String hash;

    protected AuditEvent() {
        // JPA
    }

    public UUID getId() {
        return id;
    }

    public Instant getOccurredAt() {
        return occurredAt;
    }

    public String getTraceId() {
        return traceId;
    }

    public UUID getUserId() {
        return userId;
    }

    public String getAction() {
        return action;
    }

    public String getResourceRef() {
        return resourceRef;
    }

    public String getOutcome() {
        return outcome;
    }

    public String getPrevHash() {
        return prevHash;
    }

    public String getHash() {
        return hash;
    }
}
