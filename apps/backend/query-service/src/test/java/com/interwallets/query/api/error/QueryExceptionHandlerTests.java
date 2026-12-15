package com.interwallets.query.api.error;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.web.server.ResponseStatusException;

/** Every status of the query API keeps a stable {@code code} (BP-04) and its original HTTP status. */
class QueryExceptionHandlerTests {

    private final QueryExceptionHandler handler = new QueryExceptionHandler();

    @ParameterizedTest
    @CsvSource({
        "400, invalid_range",
        "401, authorization_rejected",
        "403, authorization_rejected",
        "404, account_not_found",
        "409, request_rejected",
        "500, downstream_error",
        "502, unexpected_downstream",
        "503, downstream_unavailable",
        "504, downstream_error"})
    void mapsEachStatusToAStableCode(int status, String code) {
        ProblemDetail problem = handler.responseStatus(new ResponseStatusException(HttpStatusCode.valueOf(status)));

        assertThat(problem.getStatus()).isEqualTo(status);
        assertThat(problem.getProperties()).containsEntry("code", code);
        assertThat(problem.getTitle()).isEqualTo(code);
        // Without a reason the detail falls back to the code.
        assertThat(problem.getDetail()).isEqualTo(code);
        assertThat(problem.getType()).isEqualTo(URI.create("urn:interwallets:query:" + code));
    }

    @Test
    void keepsTheReasonAsDetail() {
        ProblemDetail problem = handler.responseStatus(
                new ResponseStatusException(HttpStatusCode.valueOf(400), "from must be before to"));

        assertThat(problem.getDetail()).isEqualTo("from must be before to");
    }
}
