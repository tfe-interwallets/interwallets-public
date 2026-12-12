package com.interwallets.consent.application.exception;

import com.interwallets.consent.domain.error.ConsentErrorCode;
import com.interwallets.consent.domain.error.ConsentException;

/**
 * The user has no link with the provider (answered as 404). A link that belongs to another user is never found
 * either, because every query filters by the token's {@code sub}: the answer does not reveal that it exists.
 */
public class LinkNotFoundException extends ConsentException {

    public LinkNotFoundException(String providerCode) {
        super(ConsentErrorCode.LINK_NOT_FOUND, "No link with provider: " + providerCode);
    }
}
