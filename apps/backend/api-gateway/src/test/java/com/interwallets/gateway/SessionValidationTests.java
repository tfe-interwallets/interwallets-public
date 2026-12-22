package com.interwallets.gateway;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;
import org.springframework.web.reactive.function.client.ClientResponse;
import org.springframework.web.reactive.function.client.ExchangeFunction;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

class SessionValidationTests {
    private static final String TOKEN = GatewayTestTokens.token("actor");
    private static final String ACTIVE = """
            {"sub":"actor","realm_access":{"roles":["wallet-user"]}}
            """;

    private ReactiveJwtDecoder decoder(ExchangeFunction exchange) {
        return SessionValidationConfiguration.withSessionCheck(
                new GatewayTestTokens.JwtTestConfig().testJwtDecoder(),
                WebClient.builder().exchangeFunction(exchange).build(), "https://issuer.example/userinfo");
    }

    private static Mono<ClientResponse> json(String body) {
        return Mono.just(ClientResponse.create(HttpStatus.OK)
                .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE).body(body).build());
    }

    @Test
    void checksEveryRequestEvenForTheSameToken() {
        var calls = new AtomicInteger();
        var decoder = decoder(request -> {
            assertEquals("Bearer " + TOKEN, request.headers().getFirst(HttpHeaders.AUTHORIZATION));
            return calls.incrementAndGet() == 1 ? json(ACTIVE)
                    : Mono.just(ClientResponse.create(HttpStatus.UNAUTHORIZED).build());
        });
        assertEquals("actor", decoder.decode(TOKEN).block().getSubject());
        assertThrows(BadJwtException.class, () -> decoder.decode(TOKEN).block());
        assertEquals(2, calls.get());
    }

    @Test
    void rejectsLostRoleDifferentSubjectAndIncompleteResponses() {
        for (String body : new String[]{ACTIVE.replace("wallet-user", "wallet-viewer"),
                ACTIVE.replace("actor", "other"), "{}", "", "invalid"}) {
            var decoder = decoder(request -> json(body));
            assertThrows(BadJwtException.class, () -> decoder.decode(TOKEN).block());
        }
    }

    @Test
    void failsClosedOnIssuerFailure() {
        var decoder = decoder(request -> Mono.error(new IllegalStateException("offline")));
        assertThrows(BadJwtException.class, () -> decoder.decode(TOKEN).block());
    }

    @Test
    void doesNotSendInvalidTokensToTheIssuer() {
        var calls = new AtomicInteger();
        var decoder = decoder(request -> {
            calls.incrementAndGet();
            return json(ACTIVE);
        });
        assertThrows(JwtException.class, () -> decoder.decode("invalid").block());
        assertEquals(0, calls.get());
    }
}
