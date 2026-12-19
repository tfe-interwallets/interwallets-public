package com.interwallets.consent.domain.consent;

import com.interwallets.consent.domain.error.ConsentErrorCode;
import com.interwallets.consent.domain.error.ConsentException;

/** The requested consent scope is unknown or unavailable for this provider (answered as 400). */
public class InvalidScopeException extends ConsentException {

    public InvalidScopeException(String scope) {
        super(ConsentErrorCode.INVALID_SCOPE, "Unsupported consent scope: " + scope);
    }
}
