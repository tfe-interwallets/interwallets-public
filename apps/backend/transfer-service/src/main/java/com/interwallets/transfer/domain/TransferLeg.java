package com.interwallets.transfer.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;

@Entity
@Table(name = "transfer_leg")
public class TransferLeg {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "order_id", nullable = false)
    private UUID orderId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private LegType type;

    @Column(name = "provider_ref", length = 128)
    private String providerRef;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private LegStatus status;

    @Column(nullable = false)
    private int attempts;

    protected TransferLeg() {
        // JPA
    }

    public static TransferLeg pending(UUID orderId, LegType type) {
        TransferLeg leg = new TransferLeg();
        leg.orderId = orderId;
        leg.type = type;
        leg.status = LegStatus.PENDING;
        return leg;
    }

    /** A missing reply after dispatch must never be mistaken for an unsent operation. */
    public void beginAttempt() {
        if (status != LegStatus.PENDING || attempts != 0) {
            throw new IllegalStateException("Operation already dispatched");
        }
        attempts++;
        status = LegStatus.UNKNOWN;
    }

    /** Only valid after an explicit pre-dispatch refusal, never after a timeout. */
    public void cancelUnsentDebit() {
        if (type != LegType.DEBIT || status != LegStatus.UNKNOWN || attempts != 1) {
            throw new IllegalStateException("No debit awaiting dispatch confirmation");
        }
        status = LegStatus.PENDING;
        attempts = 0;
    }

    public void record(ProviderResult result) {
        if (status != LegStatus.UNKNOWN && !(type == LegType.COMPENSATION && status == LegStatus.FAILED)) {
            throw new IllegalStateException("Operation is not awaiting a result");
        }
        status = result.status();
        providerRef = result.receipt();
    }

    public UUID getId() {
        return id;
    }

    public UUID getOrderId() {
        return orderId;
    }

    public LegType getType() {
        return type;
    }

    public String getProviderRef() {
        return providerRef;
    }

    public LegStatus getStatus() {
        return status;
    }

    public int getAttempts() {
        return attempts;
    }
}
