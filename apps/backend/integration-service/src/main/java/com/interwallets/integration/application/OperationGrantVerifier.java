package com.interwallets.integration.application;

import com.interwallets.integration.domain.port.ProviderOperation;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.PublicKey;
import java.security.Signature;
import java.security.spec.X509EncodedKeySpec;
import java.time.Instant;
import java.util.Base64;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "app.transfer.integrated", havingValue = "true")
public class OperationGrantVerifier {
    private final PublicKey key;

    public OperationGrantVerifier(@Value("${TRANSFER_GRANT_PUBLIC_KEY}") String encoded) throws GeneralSecurityException {
        key = KeyFactory.getInstance("Ed25519").generatePublic(new X509EncodedKeySpec(Base64.getDecoder().decode(encoded)));
    }

    public void verify(String provider, ProviderOperation op, long expires, String proof) {
        long now = Instant.now().getEpochSecond();
        if (expires <= now || expires > now + 60) {
            throw new AccessDeniedException("expired_operation_grant");
        }
        String message = String.join("\n", "integration-service", provider, op.account(), op.holder(),
                op.reference().toString(), op.kind(), Long.toString(op.cents()), op.currency(),
                String.valueOf(op.originalDebit()), op.orderId().toString(), Long.toString(expires));
        try {
            Signature signature = Signature.getInstance("Ed25519");
            signature.initVerify(key);
            signature.update(message.getBytes(StandardCharsets.UTF_8));
            if (signature.verify(Base64.getDecoder().decode(proof))) {
                return;
            }
        } catch (GeneralSecurityException | IllegalArgumentException ex) {
            throw new AccessDeniedException("invalid_operation_grant", ex);
        }
        throw new AccessDeniedException("invalid_operation_grant");
    }
}
