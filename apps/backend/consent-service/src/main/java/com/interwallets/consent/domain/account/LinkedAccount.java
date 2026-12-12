package com.interwallets.consent.domain.account;

import com.interwallets.common.model.Account;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.Objects;
import java.util.UUID;

/** Provider account associated with a link when the user links the provider (RF-04). */
@Entity
@Table(name = "linked_account")
public class LinkedAccount {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "link_id", nullable = false)
    private UUID linkId;

    @Column(name = "external_account_id", nullable = false, length = 128)
    private String externalAccountId;

    @Column(nullable = false, length = 3)
    private String currency;

    @Column(name = "masked_ref", nullable = false, length = 64)
    private String maskedRef;

    protected LinkedAccount() {
        // JPA
    }

    private LinkedAccount(UUID linkId, String externalAccountId, String currency, String maskedRef) {
        this.linkId = Objects.requireNonNull(linkId, "linkId");
        this.externalAccountId = Objects.requireNonNull(externalAccountId, "externalAccountId");
        this.currency = Objects.requireNonNull(currency, "currency");
        this.maskedRef = Objects.requireNonNull(maskedRef, "maskedRef");
    }

    public static LinkedAccount of(UUID linkId, Account account) {
        return new LinkedAccount(linkId, account.externalAccountId(), account.currency(), account.maskedRef());
    }

    /** Shared representation for query-service and transfer-service. */
    public Account toAccount(String providerCode) {
        return new Account(externalAccountId, providerCode, currency, maskedRef);
    }

    public UUID getId() {
        return id;
    }

    public UUID getLinkId() {
        return linkId;
    }

    public String getExternalAccountId() {
        return externalAccountId;
    }

    public String getCurrency() {
        return currency;
    }

    public String getMaskedRef() {
        return maskedRef;
    }
}
