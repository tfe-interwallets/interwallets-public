package com.interwallets.consent.infrastructure;

import com.interwallets.common.model.Account;
import com.interwallets.common.security.ReferenceKey;
import com.interwallets.consent.application.port.out.AccountReferences;
import com.interwallets.consent.domain.account.LinkedAccount;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.UUID;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.stereotype.Component;

@Component
public final class ProtectedReferences implements AccountReferences {
    private static final int NONCE_SIZE = 12;
    private final SecureRandom random = new SecureRandom();
    private final ReferenceKey key;
    private final SecretKeySpec encryption;

    public ProtectedReferences(ReferenceKey key) {
        this.key = key;
        this.encryption = new SecretKeySpec(key.derive("consent/aes/v1"), "AES");
    }

    @Override
    public LinkedAccount protect(UUID link, Account account) {
        UUID id = UUID.randomUUID();
        String value = account.externalAccountId();
        return new LinkedAccount(id, link, account, seal(id, link, value), index(link, value));
    }

    String index(UUID link, String value) {
        return key.fingerprint("consent/" + link, value);
    }

    byte[] seal(UUID id, UUID link, String value) {
        byte[] nonce = new byte[NONCE_SIZE];
        random.nextBytes(nonce);
        byte[] sealed = crypt(Cipher.ENCRYPT_MODE, id, link, nonce, value.getBytes(StandardCharsets.UTF_8));
        return ByteBuffer.allocate(nonce.length + sealed.length).put(nonce).put(sealed).array();
    }

    @Override
    public String reveal(LinkedAccount account) {
        ByteBuffer input = ByteBuffer.wrap(account.ciphertext());
        byte[] nonce = new byte[NONCE_SIZE];
        input.get(nonce);
        byte[] sealed = new byte[input.remaining()];
        input.get(sealed);
        return new String(crypt(Cipher.DECRYPT_MODE, account.getId(), account.getLinkId(), nonce, sealed),
                StandardCharsets.UTF_8);
    }

    private byte[] crypt(int mode, UUID id, UUID link, byte[] nonce, byte[] input) {
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(mode, encryption, new GCMParameterSpec(128, nonce));
            cipher.updateAAD(("v1/" + link + "/" + id).getBytes(StandardCharsets.UTF_8));
            return cipher.doFinal(input);
        } catch (GeneralSecurityException failure) {
            throw new IllegalStateException("Cannot protect or authenticate account reference", failure);
        }
    }
}
