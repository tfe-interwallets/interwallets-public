package com.interwallets.consent.domain.account;

import com.interwallets.common.model.Account;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.Objects;
import java.util.UUID;

/** Provider account associated with a link when the user links the provider (RF-04). */
@Entity
@Table(name = "linked_account")
public class LinkedAccount {

    @Id
    private UUID id;

    @Column(name = "link_id", nullable = false)
    private UUID linkId;

    @Column(name = "reference_ciphertext", nullable = false)
    private byte[] ciphertext;

    @Column(name = "reference_index", nullable = false, length = 64)
    private String referenceIndex;

    @Column(nullable = false, length = 3)
    private String currency;

    @Column(name = "masked_ref", nullable = false, length = 64)
    private String maskedRef;

    protected LinkedAccount() {
        // JPA
    }

    public LinkedAccount(UUID id, UUID linkId, Account account, byte[] ciphertext, String referenceIndex) {
        this.id = Objects.requireNonNull(id);
        this.linkId = Objects.requireNonNull(linkId);
        this.ciphertext = ciphertext.clone();
        this.referenceIndex = Objects.requireNonNull(referenceIndex);
        this.currency = account.currency();
        this.maskedRef = account.maskedRef();
    }

    public byte[] ciphertext() {
        return ciphertext.clone();
    }

    public UUID getId() {
        return id;
    }

    public UUID getLinkId() {
        return linkId;
    }

    public String getCurrency() {
        return currency;
    }

    public String getMaskedRef() {
        return maskedRef;
    }
}
