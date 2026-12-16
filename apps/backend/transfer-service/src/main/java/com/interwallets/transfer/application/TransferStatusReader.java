package com.interwallets.transfer.application;

import com.interwallets.transfer.api.TransferResponses.OwnTransfer;
import com.interwallets.transfer.api.TransferResponses.TransferResult;
import com.interwallets.transfer.api.TransferResponses.TransferSnapshot;
import com.interwallets.transfer.domain.TransferOrder;
import com.interwallets.transfer.infrastructure.persistence.TransferOrderRepository;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Maps durable orders to the existing web contract without inventing provider balances. */
public class TransferStatusReader implements TransferCheck {

    private final TransferExecutionService execution;
    private final TransferOrderRepository orders;

    public TransferStatusReader(TransferExecutionService execution, TransferOrderRepository orders) {
        this.execution = execution;
        this.orders = orders;
    }

    @Override
    public Optional<TransferResult> check(String userId, String transferId) {
        UUID id;
        try {
            id = UUID.fromString(transferId);
        } catch (IllegalArgumentException ex) {
            return Optional.empty();
        }
        if (!id.toString().equalsIgnoreCase(transferId)) {
            return Optional.empty();
        }
        return execution.check(userId, id).map(order -> {
            var history = orders.findByUserSubOrderByCreatedAtDescIdDesc(userId).stream()
                    .map(TransferStatusReader::toView)
                    .toList();
            return new TransferResult(new TransferSnapshot(Map.of(), history), toView(order));
        });
    }

    static OwnTransfer toView(TransferOrder order) {
        String status = switch (order.getStatus()) {
            case COMPLETED -> "completed";
            case REJECTED -> "rejected";
            default -> "pending";
        };
        return new OwnTransfer(order.getId().toString(), "Transferencia entre cuentas propias", "transfer",
                order.getSourceAccountId().toString(), order.getDestAccountId().toString(),
                order.getCreatedAt().toString(), status, order.getAmount().movePointRight(2).longValueExact(),
                order.getRejection(), order.getCurrency(), order.getNextAction());
    }
}
