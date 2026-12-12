package com.interwallets.consent.api.error;

import com.interwallets.consent.api.internal.InternalConsentController;
import com.interwallets.consent.api.provider.ConsentProviderController;
import com.interwallets.consent.domain.error.ConsentErrorCode;
import com.interwallets.consent.domain.error.ConsentException;
import java.net.URI;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Errors of the persistent API as RFC 9457 {@link ProblemDetail}. Limited to the packages of its controllers
 * ({@code api.provider} and {@code api.internal}), so a new controller there is covered without listing it, and
 * the mock ({@code api.mock}) keeps its own answers.
 *
 * <p>Every expected error is a {@link ConsentException}: its {@link ConsentErrorCode} gives the slug and the kind,
 * and the kind gives the HTTP status. A new error needs a code and a subclass, not a new method here.</p>
 */
@RestControllerAdvice(basePackageClasses = {ConsentProviderController.class, InternalConsentController.class})
public class ConsentExceptionHandler {

    @ExceptionHandler(ConsentException.class)
    ProblemDetail consentError(ConsentException ex) {
        return problem(ex.code(), ex.getMessage());
    }

    /** Two requests changed the same link at once (@Version). Thrown by Spring, not by us. The client can retry. */
    @ExceptionHandler(OptimisticLockingFailureException.class)
    ProblemDetail concurrentChange(OptimisticLockingFailureException ex) {
        return problem(ConsentErrorCode.CONCURRENT_MODIFICATION, "The link changed at the same time; retry");
    }

    private static ProblemDetail problem(ConsentErrorCode code, String detail) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status(code.kind()), detail);
        problem.setType(URI.create("urn:interwallets:consent:" + code.slug()));
        problem.setTitle(code.slug());
        return problem;
    }

    /** The only place where a kind of error becomes an HTTP status. */
    private static HttpStatus status(ConsentErrorCode.Kind kind) {
        return switch (kind) {
            case NOT_FOUND -> HttpStatus.NOT_FOUND;
            case CONFLICT -> HttpStatus.CONFLICT;
            case INVALID_INPUT -> HttpStatus.BAD_REQUEST;
        };
    }
}
