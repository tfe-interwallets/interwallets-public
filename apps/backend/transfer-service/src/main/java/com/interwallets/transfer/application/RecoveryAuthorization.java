package com.interwallets.transfer.application;

import com.interwallets.transfer.application.port.TransferAccounts;
import com.interwallets.transfer.application.port.TransferAccounts.Account;
import com.interwallets.transfer.domain.LegType;
import com.interwallets.transfer.domain.TransferOrder;
import java.util.Optional;
import java.util.UUID;

public class RecoveryAuthorization {
    public enum Decision { ALLOW, WAIT_PERMISSION, RECONFIRM }

    public record Authorization(Decision decision, Account account) {
    }

    private final TransferAccounts accounts;

    public RecoveryAuthorization(TransferAccounts accounts) {
        this.accounts = accounts;
    }

    public Authorization decide(TransferOrder order, LegType type, boolean lookup) {
        boolean destination = type == LegType.CREDIT;
        var primary = verify(order, destination ? order.getDestAccountId() : order.getSourceAccountId());
        boolean both = !lookup && type != LegType.COMPENSATION;
        if (primary.isEmpty() || (both && verify(order,
                destination ? order.getSourceAccountId() : order.getDestAccountId()).isEmpty())) {
            return new Authorization(Decision.WAIT_PERMISSION, null);
        }
        if (both && (order.getNextAction() != null
                || (type == LegType.CREDIT && order.requiresCreditReconfirmation()))) {
            return new Authorization(Decision.RECONFIRM, null);
        }
        return new Authorization(Decision.ALLOW, primary.get());
    }

    private Optional<Account> verify(TransferOrder order, UUID id) {
        return accounts.verify(order.getUserSub(), id, order.getId())
                .filter(a -> order.getCurrency().equals(a.currency()));
    }
}
