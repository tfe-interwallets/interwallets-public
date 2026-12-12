package com.interwallets.consent.domain.link;

import com.interwallets.consent.domain.error.ConsentErrorCode;
import com.interwallets.consent.domain.error.ConsentException;

/** A lifecycle transition that the current status of the link does not allow (answered as 409). */
public class InvalidLinkTransitionException extends ConsentException {

    public InvalidLinkTransitionException(ProviderLinkStatus from, String transition) {
        super(ConsentErrorCode.LINK_TRANSITION_NOT_ALLOWED,
                "Transition '" + transition + "' is not allowed from status " + from);
    }
}
