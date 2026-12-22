package com.interwallets.common.security;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.HexFormat;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/** A service-specific 256-bit root. Separate purposes by label, never serialize the root. */
public final class ReferenceKey {
    private final SecretKeySpec root;

    public ReferenceKey(String hex) {
        if (hex == null || !hex.matches("[0-9a-fA-F]{64}")) {
            throw new IllegalArgumentException("Reference protection requires a 32-byte hex key");
        }
        root = new SecretKeySpec(HexFormat.of().parseHex(hex), "HmacSHA256");
    }

    public byte[] derive(String label) {
        return mac(root, label);
    }

    public String fingerprint(String context, String value) {
        var key = new SecretKeySpec(derive("index/v1/" + context), "HmacSHA256");
        return HexFormat.of().formatHex(mac(key, value));
    }

    public void verify(String service, byte[] marker) {
        if (!MessageDigest.isEqual(derive(service + "/check/v1"), marker)) {
            throw new IllegalStateException("Reference key does not match this database");
        }
    }

    private static byte[] mac(SecretKeySpec key, String input) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(key);
            return mac.doFinal(input.getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException failure) {
            throw new IllegalStateException("Cannot authenticate reference", failure);
        }
    }
}
