package com.interwallets.transfer.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "transfer_order")
public class TransferOrder {

    @Id
    private UUID id;

    /** Keycloak {@code sub} claim. No FK to a user table by design. */
    @Column(name = "user_sub", nullable = false)
    private String userSub;

    /** References consent-service data; deliberately no cross-service FK. */
    @Column(name = "source_account_id", nullable = false)
    private UUID sourceAccountId;

    /** References consent-service data; deliberately no cross-service FK. */
    @Column(name = "dest_account_id", nullable = false)
    private UUID destAccountId;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal amount;

    @Column(nullable = false, length = 3)
    private String currency;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private TransferStatus status;

    @Column(length = 16)
    private String rejection;

    @Version
    @Column(nullable = false)
    private Long version;

    @Column(name = "next_check_at")
    private Instant nextCheckAt;

    @Column(name = "check_reserved_until")
    private Instant checkReservedUntil;

    @Column(name = "correlation_id", nullable = false)
    private UUID correlationId;

    @Column(name = "check_attempts", nullable = false)
    private int checkAttempts;

    @Enumerated(EnumType.STRING)
    @Column(name = "pending_leg", length = 16)
    private LegType pendingLeg;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected TransferOrder() {
        // JPA
    }

    public static TransferOrder create(
            UUID id, String userSub, UUID source, UUID destination,
            BigDecimal amount, String currency, UUID correlationId, Instant now) {
        TransferOrder order = new TransferOrder();
        order.id = id;
        order.userSub = userSub;
        order.sourceAccountId = source;
        order.destAccountId = destination;
        order.amount = amount;
        order.currency = currency;
        order.status = TransferStatus.CREATED;
        order.correlationId = correlationId;
        order.nextCheckAt = now;
        order.createdAt = now;
        order.updatedAt = now;
        return order;
    }

    @Column(name = "next_action")
    private String nextAction;

    @Column(name = "credit_reconfirmation_required", nullable = false)
    private boolean creditReconfirmationRequired;

    public boolean requiresCreditReconfirmation() {
        return creditReconfirmationRequired;
    }

    public String getNextAction() {
        return nextAction;
    }

    public void clearAction() {
        nextAction = null;
    }

    public void suspend(String action, Instant next) {
        if (pendingLeg == LegType.DEBIT && "RENEW".equals(action)) {
            creditReconfirmationRequired = true;
        }
        nextAction = action;
        defer(next, false);
    }

    public void reauthorize(Instant now) {
        if (!"RECONFIRM".equals(nextAction) || (checkReservedUntil != null && checkReservedUntil.isAfter(now))) {
            throw new IllegalStateException("Order cannot be resumed");
        }
        nextAction = null;
        creditReconfirmationRequired = false;
        nextCheckAt = now;
    }

    public UUID getCorrelationId() {
        return correlationId;
    }

    public boolean reserve(Instant now, Instant until, boolean manual) {
        if (nextCheckAt == null || (!manual && nextCheckAt.isAfter(now))) {
            return false;
        }
        if (checkReservedUntil != null && checkReservedUntil.isAfter(now)) {
            return false;
        }
        checkReservedUntil = until;
        return true;
    }

    public boolean ownsReservation(long version, Instant now) {
        return this.version == version && checkReservedUntil != null && checkReservedUntil.isAfter(now);
    }

    public int getCheckAttempts() {
        return checkAttempts;
    }

    public Instant getNextCheckAt() {
        return nextCheckAt;
    }

    public void defer(Instant next, boolean manual) {
        checkReservedUntil = null;
        if (!manual || nextCheckAt == null) {
            nextCheckAt = next;
            if (checkAttempts < Integer.MAX_VALUE) {
                checkAttempts++;
            }
        }
    }

    public LegType nextOperation() {
        return switch (status) {
            case CREATED -> LegType.DEBIT;
            case DEBITED -> LegType.CREDIT;
            case COMPENSATING -> LegType.COMPENSATION;
            case PENDING_VERIFICATION -> pendingLeg;
            default -> throw new IllegalStateException("No write allowed for " + status);
        };
    }

    public void apply(TransferLeg leg, ProviderResult result, Instant now) {
        if (!id.equals(leg.getOrderId()) || leg.getType() != nextOperation()) {
            throw new IllegalStateException("Unexpected transfer operation");
        }
        nextAction = null;
        leg.record(result);
        updatedAt = now;
        checkReservedUntil = null;
        checkAttempts = 0;
        pendingLeg = null;
        nextCheckAt = null;
        if (leg.getStatus() == LegStatus.UNKNOWN) {
            status = TransferStatus.PENDING_VERIFICATION;
            pendingLeg = leg.getType();
            return;
        }

        boolean confirmed = leg.getStatus() == LegStatus.CONFIRMED;
        switch (leg.getType()) {
            case DEBIT -> {
                status = confirmed ? TransferStatus.DEBITED : TransferStatus.REJECTED;
                rejection = result.rejection();
            }
            case CREDIT -> {
                status = confirmed ? TransferStatus.COMPLETED : TransferStatus.COMPENSATING;
                rejection = result.rejection();
            }
            case COMPENSATION -> {
                status = confirmed ? TransferStatus.REJECTED : TransferStatus.PENDING_VERIFICATION;
                if (!confirmed) {
                    pendingLeg = leg.getType();
                }
            }
        }
        if (status == TransferStatus.DEBITED || status == TransferStatus.COMPENSATING) {
            nextCheckAt = now;
        }
    }

    public String getRejection() {
        return status == TransferStatus.REJECTED ? rejection : null;
    }

    public UUID getId() {
        return id;
    }

    public String getUserSub() {
        return userSub;
    }

    public UUID getSourceAccountId() {
        return sourceAccountId;
    }

    public UUID getDestAccountId() {
        return destAccountId;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public String getCurrency() {
        return currency;
    }

    public TransferStatus getStatus() {
        return status;
    }

    public Long getVersion() {
        return version;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
