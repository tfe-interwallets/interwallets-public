package com.interwallets.consent.application.exception;

import com.interwallets.consent.domain.error.ConsentErrorCode;
import com.interwallets.consent.domain.error.ConsentException;

/** The provider code is not in the catalog (answered as 404). */
public class UnknownProviderException extends ConsentException {

    public UnknownProviderException(String code) {
        super(ConsentErrorCode.PROVIDER_NOT_FOUND, "Unknown provider: " + code);
    }
}
