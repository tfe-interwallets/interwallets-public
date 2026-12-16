package com.interwallets.integration.infrastructure.adapter;

import com.interwallets.integration.domain.port.OperationOutcome;
import com.interwallets.integration.domain.port.ProviderOperation;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import tools.jackson.databind.JsonNode;

/** A missing or malformed receipt never authorizes a refund. */
record OperationClient(RestClient client, String path, String state, String accepted, String reference) {
    OperationOutcome execute(ProviderOperation op, Map<String, Object> body) {
        if (!Set.of("DEBIT", "CREDIT", "REFUND").contains(op.kind())) {
            return OperationOutcome.unsupported();
        }
        if (op.originalDebit() != null) {
            body.put("originalDebit", op.originalDebit());
        }
        return send(client.post().uri(path + "/{operation}", op.account(),
                op.kind().toLowerCase(Locale.ROOT)).body(body), op);
    }

    OperationOutcome lookup(ProviderOperation op) {
        return send(client.get().uri(path + "/operations/{ref}", op.account(), op.reference()), op);
    }

    private OperationOutcome send(RestClient.RequestHeadersSpec<?> request, ProviderOperation operation) {
        try {
            JsonNode body = request.header("X-Holder", operation.holder())
                    .header("X-Order-Id", operation.orderId().toString()).retrieve().body(JsonNode.class);
            if (body == null) {
                return OperationOutcome.unknown();
            }
            String status = body.path(state).asString("");
            String receipt = body.path(reference).asString("");
            if (accepted.equals(status) && body.path(reference).isString() && !receipt.isBlank() && receipt.length() <= 128) {
                return new OperationOutcome("CONFIRMED", receipt, null);
            }
            String reason = body.path("reason").asString("");
            if ("REJECTED".equals(status) && ("balance".equals(reason) || "provider".equals(reason))) {
                return new OperationOutcome("FAILED", null, reason);
            }
        } catch (RestClientException ex) {
            return OperationOutcome.unknown();
        }
        return OperationOutcome.unknown();
    }
}
