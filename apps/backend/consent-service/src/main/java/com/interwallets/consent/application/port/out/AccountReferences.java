package com.interwallets.consent.application.port.out;

import com.interwallets.common.model.Account;
import com.interwallets.consent.domain.account.LinkedAccount;
import java.util.UUID;

public interface AccountReferences {
    LinkedAccount protect(UUID link, Account account);
    String reveal(LinkedAccount account);
}
