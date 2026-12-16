package com.interwallets.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.interwallets.integration.api.internal.ProviderOperationsController;
import com.interwallets.integration.application.OperationGrantVerifier;
import com.interwallets.integration.domain.port.OperationOutcome;
import com.interwallets.integration.domain.port.ProviderAdapter;
import com.interwallets.integration.domain.port.ProviderOperation;
import com.interwallets.integration.infrastructure.adapter.ProviderAdapterRegistry;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.Signature;
import java.time.Instant;
import java.util.Base64;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.server.ResponseStatusException;

class OperationAuthorizationTests {
    private final ProviderAdapter adapter = mock(ProviderAdapter.class);
    private final ProviderAdapterRegistry registry = mock(ProviderAdapterRegistry.class);
    private final UUID order = UUID.randomUUID();
    private final UUID reference = UUID.randomUUID();
    private final long now = Instant.now().getEpochSecond();
    private final long expires = now + 45;
    private KeyPair keys;
    private ProviderOperationsController controller;

    @BeforeEach
    void setup() throws Exception {
        keys = KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
        var encoded = Base64.getEncoder().encodeToString(keys.getPublic().getEncoded());
        controller = new ProviderOperationsController(registry, new OperationGrantVerifier(encoded), 300);
        when(registry.find("sim-a")).thenReturn(Optional.of(adapter));
    }

    private ProviderOperation operation(String kind) {
        return new ProviderOperation("A-0001", "customer-1", reference, kind, 100, "ARS", null, order);
    }

    private String sign(String kind) throws Exception {
        String grant = String.join("\n", "integration-service", "sim-a", "A-0001", "customer-1",
                reference.toString(), kind, "100", "ARS", "null", order.toString(), Long.toString(expires));
        var signature = Signature.getInstance("Ed25519");
        signature.initSign(keys.getPrivate());
        signature.update(grant.getBytes(StandardCharsets.UTF_8));
        return Base64.getEncoder().encodeToString(signature.sign());
    }

    private Jwt token(String client, long timestamp) {
        return Jwt.withTokenValue("test").header("alg", "RS256").claim("azp", client)
                .claim("acr", "2").claim("otp_verified_at", timestamp).build();
    }

    @Test
    void allowsOnlyTheSignedOperationAndOriginalReference() throws Exception {
        var debit = operation("DEBIT");
        var credit = operation("CREDIT");
        var receipt = new OperationOutcome("CONFIRMED", "receipt", null);
        when(adapter.execute(debit)).thenReturn(receipt);
        when(adapter.execute(credit)).thenReturn(receipt);
        when(adapter.lookup(any())).thenReturn(receipt);
        assertThat(controller.execute("sim-a", debit.account(), debit, expires, sign("DEBIT"), token("web", now)))
                .isEqualTo(receipt);
        assertThat(controller.execute("sim-a", credit.account(), credit, expires, sign("CREDIT"),
                token("transfer-service", now))).isEqualTo(receipt);
        assertThat(controller.lookup("sim-a", debit.account(), reference, order, debit.holder())).isEqualTo(receipt);
    }

    @Test
    void refusesTechnicalDebitsAndInvalidFactorTimes() throws Exception {
        var debit = operation("DEBIT");
        var proof = sign("DEBIT");
        assertThatThrownBy(() -> controller.execute("sim-a", debit.account(), debit, expires, proof,
                token("transfer-service", now))).isInstanceOf(AccessDeniedException.class);
        for (long timestamp : new long[]{now - 300, now + 60}) {
            assertThat(controller.execute("sim-a", debit.account(), debit, expires, proof, token("web", timestamp))
                    .status()).isEqualTo("NOT_DISPATCHED");
        }
        verifyNoInteractions(adapter);
    }

    @Test
    void rejectsExpiredMalformedAndMismatchedProofs() throws Exception {
        var debit = operation("DEBIT");
        var user = token("web", now);
        var proof = sign("CREDIT");
        for (long deadline : new long[]{now - 1, expires, now + 180}) {
            assertThatThrownBy(() -> controller.execute("sim-a", debit.account(), debit, deadline, proof, user))
                    .isInstanceOf(AccessDeniedException.class);
        }
        assertThatThrownBy(() -> controller.execute("sim-a", debit.account(), debit, expires, "!", user))
                .isInstanceOf(AccessDeniedException.class);
        verifyNoInteractions(adapter);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "customer", "other-2"})
    void rejectsInvalidHoldersBeforeLookup(String holder) {
        assertThatThrownBy(() -> controller.lookup("sim-a", "A-0001", reference, order, holder))
                .isInstanceOf(ResponseStatusException.class);
        verifyNoInteractions(adapter);
    }
}
