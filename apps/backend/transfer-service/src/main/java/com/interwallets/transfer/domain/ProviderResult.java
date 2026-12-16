package com.interwallets.transfer.domain;

/** FAILED means the provider guarantees that the operation cannot be applied later. */
public record ProviderResult(LegStatus status, String receipt, String rejection) {

    public ProviderResult {
        boolean valid = switch (status) {
            case CONFIRMED -> receipt != null && !receipt.isBlank() && receipt.length() <= 128 && rejection == null;
            case FAILED -> receipt == null && ("balance".equals(rejection) || "provider".equals(rejection));
            case UNKNOWN -> receipt == null && rejection == null;
            case PENDING -> false;
        };
        if (!valid) {
            throw new IllegalArgumentException("Inconsistent provider result");
        }
    }

    public static ProviderResult confirmed(String receipt) {
        return new ProviderResult(LegStatus.CONFIRMED, receipt, null);
    }

    public static ProviderResult rejected(String reason) {
        return new ProviderResult(LegStatus.FAILED, null, reason);
    }

    public static ProviderResult unknown() {
        return new ProviderResult(LegStatus.UNKNOWN, null, null);
    }
}
