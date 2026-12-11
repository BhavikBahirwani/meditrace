package com.meditrace.util;

import com.meditrace.testsupport.TestData;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.security.KeyPair;
import java.security.PrivateKey;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests for {@link SignatureUtil}: RSA sign / verify, key encoding, fingerprints and the
 * password-encrypted private key.
 */
class SignatureUtilTest {

    private static final KeyPair KEYS = TestData.KEYS;

    @Test
    @DisplayName("a signature verifies only for the same text and the signer's public key")
    void signAndVerify() {
        String message = SignatureUtil.message("tx-hash", "packs-hash");
        String signature = SignatureUtil.sign(KEYS.getPrivate(), message);

        assertTrue(SignatureUtil.verify(KEYS.getPublic(), message, signature));
        assertFalse(SignatureUtil.verify(KEYS.getPublic(), SignatureUtil.message("tx-hash", "other"), signature));
        KeyPair other = SignatureUtil.generateKeyPair();
        assertFalse(SignatureUtil.verify(other.getPublic(), message, signature));
        assertFalse(SignatureUtil.verify(KEYS.getPublic(), message, "not-base64!"));
        assertFalse(SignatureUtil.verify(null, message, signature));
        assertEquals(SignatureUtil.message("a", null), SignatureUtil.message("a", ""));
    }

    @Test
    @DisplayName("public keys round-trip through Base64; fingerprints are short and stable")
    void publicKeyEncoding() {
        String encoded = SignatureUtil.encodePublicKey(KEYS.getPublic());
        assertEquals(KEYS.getPublic(), SignatureUtil.decodePublicKey(encoded));
        assertNull(SignatureUtil.decodePublicKey("bm90IGEga2V5"));
        assertNull(SignatureUtil.decodePublicKey(" "));
        assertEquals(16, SignatureUtil.fingerprint(encoded).length());
        assertEquals(SignatureUtil.fingerprint(encoded), SignatureUtil.fingerprint(encoded));
        assertNull(SignatureUtil.fingerprint(null));
    }

    @Test
    @DisplayName("the private key is encrypted with the password; only that password decrypts it")
    void privateKeyEncryption() {
        String stored = SignatureUtil.encryptPrivateKey(KEYS.getPrivate(), "demo1234");
        assertTrue(stored.startsWith("v1:"));
        assertFalse(stored.contains(SignatureUtil.encodePublicKey(KEYS.getPublic())));

        PrivateKey back = SignatureUtil.decryptPrivateKey(stored, "demo1234");
        assertEquals(KEYS.getPrivate(), back);
        assertNull(SignatureUtil.decryptPrivateKey(stored, "demo12345"));
        assertNull(SignatureUtil.decryptPrivateKey("v2:a:b:c", "demo1234"));
        assertNull(SignatureUtil.decryptPrivateKey(null, "demo1234"));
        // a fresh salt and IV every time
        assertNotEquals(stored, SignatureUtil.encryptPrivateKey(KEYS.getPrivate(), "demo1234"));
    }

    @Test
    @DisplayName("changing one character of the encrypted key is detected by AES-GCM")
    void encryptedKeyIntegrity() {
        String stored = SignatureUtil.encryptPrivateKey(KEYS.getPrivate(), "demo1234");
        int last = stored.length() - 20;              // inside the ciphertext, away from Base64 padding
        char flipped = stored.charAt(last) == 'A' ? 'B' : 'A';
        String damaged = stored.substring(0, last) + flipped + stored.substring(last + 1);
        assertNull(SignatureUtil.decryptPrivateKey(damaged, "demo1234"));
    }
}
