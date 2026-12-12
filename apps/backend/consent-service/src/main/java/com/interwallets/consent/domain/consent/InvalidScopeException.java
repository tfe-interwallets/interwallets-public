package com.interwallets.consent.domain.consent;

import com.interwallets.consent.domain.error.ConsentErrorCode;
import com.interwallets.consent.domain.error.ConsentException;

/** The requested consent scope is not {@code READ} or {@code TRANSFER} (answered as 400). */
public class InvalidScopeException extends ConsentException {

    public InvalidScopeException(String scope) {
        super(ConsentErrorCode.INVALID_SCOPE, "Unknown consent scope: " + scope);
    }
}
