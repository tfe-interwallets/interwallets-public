package com.interwallets.transfer.application;

import com.interwallets.transfer.api.TransferResponses.TransferResult;
import java.util.Optional;

public interface TransferCheck {

    Optional<TransferResult> check(String userId, String transferId);
}
