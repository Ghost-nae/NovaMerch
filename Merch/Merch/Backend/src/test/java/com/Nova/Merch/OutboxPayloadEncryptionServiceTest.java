package com.Nova.Merch;

import com.Nova.Merch.Notification.Service.OutboxPayloadEncryptionService;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class OutboxPayloadEncryptionServiceTest {

    private static final String TEST_KEY =
            "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=";

    @Test
    void shouldEncryptAndDecryptPayloadWithoutPersistingPlaintext() {
        OutboxPayloadEncryptionService encryptionService =
                new OutboxPayloadEncryptionService(TEST_KEY);
        String rawToken = "one-time-merchant-setup-token";

        String encrypted = encryptionService.encrypt(rawToken);

        assertNotEquals(rawToken, encrypted);
        assertFalse(encrypted.contains(rawToken));
        assertEquals(rawToken, encryptionService.decrypt(encrypted));
        assertNotEquals(encrypted, encryptionService.encrypt(rawToken));
    }

    @Test
    void shouldRejectPayloadWhenEncryptionKeyIsNotExactly256Bits() {
        assertThrows(
                IllegalStateException.class,
                () -> new OutboxPayloadEncryptionService("c2hvcnQ=")
        );
    }

    @Test
    void shouldRejectTamperedCiphertext() {
        OutboxPayloadEncryptionService encryptionService =
                new OutboxPayloadEncryptionService(TEST_KEY);
        String encrypted = encryptionService.encrypt("sensitive-token");
        char replacement = encrypted.charAt(encrypted.length() - 1) == 'A' ? 'B' : 'A';
        String tampered = encrypted.substring(0, encrypted.length() - 1) + replacement;

        assertThrows(
                IllegalStateException.class,
                () -> encryptionService.decrypt(tampered)
        );
    }
}
