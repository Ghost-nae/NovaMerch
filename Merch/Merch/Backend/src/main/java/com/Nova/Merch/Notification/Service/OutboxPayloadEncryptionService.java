package com.Nova.Merch.Notification.Service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;

@Service
@Lazy
public class OutboxPayloadEncryptionService {

    private static final int NONCE_LENGTH = 12;
    private static final int TAG_LENGTH_BITS = 128;

    private final byte[] key;
    private final SecureRandom secureRandom = new SecureRandom();

    public OutboxPayloadEncryptionService(
            @Value("${onboarding.encryption-key:}") String encodedKey
    ) {
        if (encodedKey == null || encodedKey.isBlank()) {
            throw new IllegalStateException("ONBOARDING_ENCRYPTION_KEY must be configured");
        }

        try {
            this.key = Base64.getDecoder().decode(encodedKey);
        } catch (IllegalArgumentException exception) {
            throw new IllegalStateException("ONBOARDING_ENCRYPTION_KEY must be valid Base64", exception);
        }

        if (this.key.length != 32) {
            throw new IllegalStateException("ONBOARDING_ENCRYPTION_KEY must decode to exactly 32 bytes");
        }
    }

    public String encrypt(String plaintext) {
        try {
            byte[] nonce = new byte[NONCE_LENGTH];
            secureRandom.nextBytes(nonce);

            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(
                    Cipher.ENCRYPT_MODE,
                    new SecretKeySpec(key, "AES"),
                    new GCMParameterSpec(TAG_LENGTH_BITS, nonce)
            );

            byte[] ciphertext = cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));
            ByteBuffer envelope = ByteBuffer.allocate(nonce.length + ciphertext.length);
            envelope.put(nonce);
            envelope.put(ciphertext);
            return Base64.getEncoder().encodeToString(envelope.array());
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("Unable to protect invitation payload", exception);
        }
    }

    public String decrypt(String encryptedPayload) {
        try {
            byte[] envelope = Base64.getDecoder().decode(encryptedPayload);
            if (envelope.length <= NONCE_LENGTH) {
                throw new IllegalArgumentException("Invalid encrypted payload");
            }

            ByteBuffer buffer = ByteBuffer.wrap(envelope);
            byte[] nonce = new byte[NONCE_LENGTH];
            buffer.get(nonce);
            byte[] ciphertext = new byte[buffer.remaining()];
            buffer.get(ciphertext);

            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(
                    Cipher.DECRYPT_MODE,
                    new SecretKeySpec(key, "AES"),
                    new GCMParameterSpec(TAG_LENGTH_BITS, nonce)
            );
            return new String(cipher.doFinal(ciphertext), StandardCharsets.UTF_8);
        } catch (GeneralSecurityException | IllegalArgumentException exception) {
            throw new IllegalStateException("Unable to decrypt invitation payload", exception);
        }
    }
}
