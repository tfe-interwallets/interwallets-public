package com.interwallets.query.application;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.Base64;
import java.util.HexFormat;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/** Stable public IDs, scoped to a provider and link. Provider identifiers may contain the account itself. */
public final class MovementIds {
    private static final String ALGORITHM = "HmacSHA256";
    private final SecretKeySpec key;

    public MovementIds(String hexKey) {
        if (hexKey == null || !hexKey.matches("[0-9a-fA-F]{64}")) {
            throw new IllegalArgumentException("QUERY_MOVEMENT_KEY must contain 32 bytes in hexadecimal");
        }
        key = new SecretKeySpec(HexFormat.of().parseHex(hexKey), ALGORITHM);
    }

    public String publicId(LinkedAccount account, String movementId) {
        try {
            Mac mac = Mac.getInstance(ALGORITHM);
            mac.init(key);
            for (String component : new String[]{account.providerCode(), account.id(), movementId}) {
                byte[] bytes = component.getBytes(StandardCharsets.UTF_8);
                mac.update(ByteBuffer.allocate(Integer.BYTES).putInt(bytes.length).array());
                mac.update(bytes);
            }
            return Base64.getUrlEncoder().withoutPadding().encodeToString(mac.doFinal());
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("Cannot generate movement ID", ex);
        }
    }
}
