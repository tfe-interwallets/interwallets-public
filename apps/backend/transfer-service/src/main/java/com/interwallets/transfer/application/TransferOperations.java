package com.interwallets.transfer.application;

import com.interwallets.transfer.api.TransferResponses.TransferDraft;
import com.interwallets.transfer.api.TransferResponses.TransferResult;
import com.interwallets.transfer.api.TransferResponses.TransferSnapshot;

/** Operations exposed to the web, scoped to the authenticated subject. */
public interface TransferOperations extends TransferCheck {

    TransferSnapshot snapshot(String userId);

    /** An unknown account invalidates the draft. A business rejection is a normal result. */
    TransferResult send(String userId, String idempotencyKey, TransferDraft draft);

    class UnknownAccountException extends RuntimeException {
    }
}
