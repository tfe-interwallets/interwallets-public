package com.interwallets.integration.domain.port;

public record OperationOutcome(String status, String receipt, String rejection) {
    public static OperationOutcome unknown() {
        return new OperationOutcome("UNKNOWN", null, null);
    }

    public static OperationOutcome unsupported() {
        return new OperationOutcome("FAILED", null, "provider");
    }
}
