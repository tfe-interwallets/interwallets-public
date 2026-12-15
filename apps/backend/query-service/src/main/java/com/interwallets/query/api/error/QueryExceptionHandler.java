package com.interwallets.query.api.error;

import com.interwallets.query.api.QueryController;
import com.interwallets.query.application.DownstreamUnavailableException;
import java.net.URI;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;

/**
 * Errors of the query API as RFC 9457 {@link ProblemDetail} with a stable {@code code} property (BP-04), the same
 * shape consent-service and integration-service already answer.
 *
 * <p>Limited to the package of {@link QueryController}, so a new controller there is covered without listing it. The
 * HTTP status is preserved: the web BFF maps it (401/403 pass through, 5xx becomes 502), and the browser never reads
 * this body, so adding {@code code}/{@code type}/{@code title} is backwards compatible.</p>
 */
@RestControllerAdvice(basePackageClasses = QueryController.class)
public class QueryExceptionHandler {

    /** consent-service did not answer: without the accounts there is nothing to read. */
    @ExceptionHandler(DownstreamUnavailableException.class)
    ProblemDetail consentUnavailable(DownstreamUnavailableException ex) {
        return problem(HttpStatus.SERVICE_UNAVAILABLE, "consent_unavailable", ex.getMessage());
    }

    @ExceptionHandler(ResponseStatusException.class)
    ProblemDetail responseStatus(ResponseStatusException ex) {
        HttpStatusCode status = ex.getStatusCode();
        String code = switch (status.value()) {
            case 400 -> "invalid_range";
            case 401, 403 -> "authorization_rejected";
            case 404 -> "account_not_found";
            case 502 -> "unexpected_downstream";
            case 503 -> "downstream_unavailable";
            default -> status.value() >= 500 ? "downstream_error" : "request_rejected";
        };
        return problem(status, code, ex.getReason() == null ? code : ex.getReason());
    }

    private static ProblemDetail problem(HttpStatusCode status, String code, String detail) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setType(URI.create("urn:interwallets:query:" + code));
        problem.setTitle(code);
        problem.setProperty("code", code);
        return problem;
    }
}
