package com.interwallets.query.application;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/**
 * consent-service did not answer: without the list of accounts there is nothing to consult, so the whole query
 * answers 503 (a provider failure, instead, only makes the query partial).
 */
@ResponseStatus(HttpStatus.SERVICE_UNAVAILABLE)
public class DownstreamUnavailableException extends RuntimeException {

    public DownstreamUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
