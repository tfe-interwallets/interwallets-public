package com.interwallets.transfer.infrastructure.client;

import com.interwallets.transfer.infrastructure.client.IntegrationProvider.Request;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.Signature;
import java.security.spec.PKCS8EncodedKeySpec;
import java.util.Base64;

public class OperationGrantIssuer {
    private final PrivateKey key;

    public OperationGrantIssuer(String encoded) throws GeneralSecurityException {
        key = KeyFactory.getInstance("Ed25519").generatePrivate(new PKCS8EncodedKeySpec(Base64.getDecoder().decode(encoded)));
    }

    public String sign(String provider, Request op, long expires) {
        String message = String.join("\n", "integration-service", provider, op.account(), op.holder(),
                op.reference().toString(), op.kind(), Long.toString(op.cents()), op.currency(),
                String.valueOf(op.originalDebit()), op.orderId().toString(), Long.toString(expires));
        try {
            Signature signature = Signature.getInstance("Ed25519");
            signature.initSign(key);
            signature.update(message.getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(signature.sign());
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("Cannot authorize operation", ex);
        }
    }
}
