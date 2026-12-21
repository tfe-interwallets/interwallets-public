package com.interwallets.query.application;

/**
 * Single provider read failed or was rejected by integration-service (404, 408, 429, 5xx or transport/timeout).
 *
 * <p>{@link RemoteQueryReader} catches only this failure (and direct HTTP/transport failures) to mark the provider
 * unavailable (RF-18), instead of swallowing deserialisation or programming bugs. The message never includes the
 * provider's external account id (RNF-41).</p>
 */
public class ProviderReadException extends RuntimeException {

    public static final class CircuitOpen extends ProviderReadException {
        public CircuitOpen(ProviderReadException cause) {
            super(cause.getMessage(), cause);
        }
    }

    public ProviderReadException(String message, Throwable cause) {
        super(message, cause);
    }

    public ProviderReadException(String message) {
        super(message);
    }
}
