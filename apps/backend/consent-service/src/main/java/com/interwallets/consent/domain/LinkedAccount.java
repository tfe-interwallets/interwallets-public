package com.interwallets.consent.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;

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
