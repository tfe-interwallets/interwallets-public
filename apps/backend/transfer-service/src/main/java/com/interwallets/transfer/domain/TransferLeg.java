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
