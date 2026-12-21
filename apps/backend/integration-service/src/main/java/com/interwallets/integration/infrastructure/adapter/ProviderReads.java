package com.interwallets.integration.infrastructure.adapter;

import com.interwallets.integration.domain.port.MalformedProviderResponse;
import com.interwallets.integration.domain.port.ProviderCredentialsException;
import com.interwallets.integration.domain.port.ProviderUnavailableException;
import com.interwallets.integration.domain.port.UnknownProviderAccountException;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.Currency;
import java.util.function.Supplier;
import java.util.regex.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

/**
 * Shared helpers of the read adapters: HTTP failures to {@link ProviderReadException} and payload validation
 * (RNF-40). Adapters never let a provider payload through without these checks.
 */
final class ProviderReads {

    private static final Pattern CURRENCY = Pattern.compile("^[A-Z]{3}$");

    private final String providerCode;

    ProviderReads(String providerCode) {
        this.providerCode = providerCode;
    }

    /**
     * Runs one HTTP read and normalises its failures. Messages never include the provider's external account id
     * (RNF-41): they reach the logs and the {@code ProviderError} body.
     */
    <T> T call(Supplier<T> request) {
        try {
            T body = request.get();
            if (body == null) {
                throw malformed("empty body");
            }
            return body;
        } catch (RestClientResponseException ex) {
            int status = ex.getStatusCode().value();
            if (status == HttpStatus.NOT_FOUND.value()) {
                throw new UnknownProviderAccountException(providerCode);
            }
            // BP-07: a rejected credential is a configuration failure, not a malformed payload.
            if (status == HttpStatus.UNAUTHORIZED.value() || status == HttpStatus.FORBIDDEN.value()) {
                throw new ProviderCredentialsException(providerCode);
            }
            // BP-07: throttling and provider timeouts are transient: 503 (retryable), not 502 "malformed".
            if (status == HttpStatus.REQUEST_TIMEOUT.value()) {
                throw new ProviderUnavailableException(
                        providerCode, "provider_timeout", providerCode + " timed out", ex);
            }
            if (status == HttpStatus.TOO_MANY_REQUESTS.value()) {
                throw new ProviderUnavailableException(
                        providerCode, "provider_throttled", providerCode + " throttled the request", ex);
            }
            if (ex.getStatusCode().is5xxServerError()) {
                throw new ProviderUnavailableException(
                        providerCode, "provider_error", providerCode + " answered " + status, ex);
            }
            throw malformed("unexpected status " + status, ex);
        } catch (ResourceAccessException ex) {
            // Connection refused, connect or read timeout.
            throw new ProviderUnavailableException(
                    providerCode, "provider_unavailable", providerCode + " did not answer", ex);
        } catch (RestClientException ex) {
            // The body could not be read as the expected JSON.
            throw malformed("unreadable body", ex);
        }
    }

    MalformedProviderResponse malformed(String detail) {
        return new MalformedProviderResponse(providerCode, detail);
    }

    private MalformedProviderResponse malformed(String detail, Throwable cause) {
        return new MalformedProviderResponse(providerCode, detail, cause);
    }

    <T> T required(T value, String field) {
        if (value == null || (value instanceof String text && text.isBlank())) {
            throw MalformedProviderResponse.incomplete(providerCode, field);
        }
        return value;
    }

    /** ISO 4217 code, upper case; returns the JDK currency to know its decimals. */
    Currency currency(String code) {
        required(code, "currency");
        if (!CURRENCY.matcher(code).matches()) {
            throw malformed("invalid currency " + code);
        }
        try {
            return Currency.getInstance(code);
        } catch (IllegalArgumentException ex) {
            throw malformed("unknown currency " + code);
        }
    }

    BigDecimal nonNegative(BigDecimal amount, String field) {
        required(amount, field);
        if (amount.signum() < 0) {
            throw malformed("negative " + field);
        }
        return amount;
    }

    BigDecimal decimal(String value, String field) {
        required(value, field);
        try {
            return nonNegative(new BigDecimal(value), field);
        } catch (NumberFormatException ex) {
            throw malformed("invalid " + field);
        }
    }

    /** Minor units to an amount with the decimals of the currency (USD 987654 → 9876.54). */
    BigDecimal minor(Long value, Currency currency, String field) {
        required(value, field);
        int digits = Math.max(currency.getDefaultFractionDigits(), 0);
        return nonNegative(BigDecimal.valueOf(value, digits), field);
    }

    Instant instant(String value, String field) {
        required(value, field);
        try {
            return Instant.parse(value);
        } catch (DateTimeParseException ex) {
            throw malformed("invalid " + field);
        }
    }

    Instant epochMillis(Long value, String field) {
        required(value, field);
        if (value <= 0) {
            throw malformed("invalid " + field);
        }
        return Instant.ofEpochMilli(value);
    }

    void sameAccount(String expected, String actual) {
        if (actual != null && !actual.equals(expected)) {
            throw malformed("account mismatch");
        }
    }

    void pageSize(int size, int limit) {
        if (size > limit) {
            throw malformed("page of " + size + " items for a limit of " + limit);
        }
    }
}
