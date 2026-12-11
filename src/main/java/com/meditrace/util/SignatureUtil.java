package com.meditrace.util;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.SecureRandom;
import java.security.Signature;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;
import javax.crypto.Cipher;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * RSA digital signatures for supply-chain records (standard JDK crypto only).
 *
 * <ul>
 *   <li>Every participant gets an RSA-2048 key pair when they register. The public key is
 *       stored in {@code users.public_key} (Base64 X.509) so anyone can check signatures.</li>
 *   <li>The private key is stored encrypted with AES-256-GCM under a key derived from the
 *       user's own password (PBKDF2-HMAC-SHA256). The server cannot use it until the user signs
 *       in; it is then kept only in memory for that session.</li>
 *   <li>Records are signed with SHA256withRSA over a fixed text built by {@link #message}.</li>
 * </ul>
 */
public final class SignatureUtil {

    /** RSA modulus size. 2048 bits is the current minimum recommended size. */
    public static final int KEY_BITS = 2048;
    private static final String SIGNATURE_ALGORITHM = "SHA256withRSA";
    private static final String KDF_ALGORITHM = "PBKDF2WithHmacSHA256";
    private static final int KDF_ITERATIONS = 120_000;
    private static final int SALT_BYTES = 16;
    private static final int IV_BYTES = 12;
    private static final int GCM_TAG_BITS = 128;
    /** Prefix of the stored encrypted key, so the format can change later. */
    private static final String ENC_VERSION = "v1";
    /** Domain separation: a MediTrace signature can never be reused as some other signed text. */
    private static final String MESSAGE_PREFIX = "MediTrace record signature v1";

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final Base64.Encoder B64 = Base64.getEncoder();
    private static final Base64.Decoder B64D = Base64.getDecoder();

    private SignatureUtil() {
    }

    /**
     * Generates a new RSA key pair.
     *
     * @return a fresh key pair
     */
    public static KeyPair generateKeyPair() {
        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(KEY_BITS, RANDOM);
            return generator.generateKeyPair();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("RSA is not available in this JVM", e);
        }
    }

    /**
     * The exact text that is signed for one sealed record.
     *
     * @param txHash      fingerprint of the transaction row
     * @param contentHash batch fingerprint (registration) or pack-list fingerprint (handover); may be null
     * @return the text to sign / verify
     */
    public static String message(String txHash, String contentHash) {
        return MESSAGE_PREFIX + "|" + txHash + "|" + (contentHash == null ? "" : contentHash);
    }

    /**
     * Signs a text.
     *
     * @param key     the signer's private key
     * @param message the text, usually from {@link #message}
     * @return the Base64 signature
     */
    public static String sign(PrivateKey key, String message) {
        try {
            Signature signer = Signature.getInstance(SIGNATURE_ALGORITHM);
            signer.initSign(key);
            signer.update(message.getBytes(StandardCharsets.UTF_8));
            return B64.encodeToString(signer.sign());
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Could not sign the record", e);
        }
    }

    /**
     * Checks a signature. Never throws: malformed input simply does not verify.
     *
     * @param key       the claimed signer's public key
     * @param message   the text that should have been signed
     * @param signature the Base64 signature
     * @return true only if the signature is valid for this key and text
     */
    public static boolean verify(PublicKey key, String message, String signature) {
        if (key == null || message == null || signature == null) {
            return false;
        }
        try {
            Signature verifier = Signature.getInstance(SIGNATURE_ALGORITHM);
            verifier.initVerify(key);
            verifier.update(message.getBytes(StandardCharsets.UTF_8));
            return verifier.verify(B64D.decode(signature));
        } catch (GeneralSecurityException | IllegalArgumentException e) {
            return false;
        }
    }

    /**
     * Encodes a public key for the {@code users.public_key} column.
     *
     * @param key the public key
     * @return Base64 of its X.509 encoding
     */
    public static String encodePublicKey(PublicKey key) {
        return B64.encodeToString(key.getEncoded());
    }

    /**
     * Decodes a stored public key.
     *
     * @param base64 the column value
     * @return the key, or null if the value is empty or not a valid RSA public key
     */
    public static PublicKey decodePublicKey(String base64) {
        if (base64 == null || base64.isBlank()) {
            return null;
        }
        try {
            return KeyFactory.getInstance("RSA").generatePublic(new X509EncodedKeySpec(B64D.decode(base64)));
        } catch (GeneralSecurityException | IllegalArgumentException e) {
            return null;
        }
    }

    /**
     * Short, stable identifier of a public key: the first 16 hex characters of its SHA-256.
     * Sealed in each block so a later swap of the key in the users table is detected.
     *
     * @param base64PublicKey the stored public key
     * @return the fingerprint, or null if there is no key
     */
    public static String fingerprint(String base64PublicKey) {
        if (base64PublicKey == null || base64PublicKey.isBlank()) {
            return null;
        }
        return HashUtil.sha256Hex(base64PublicKey).substring(0, 16);
    }

    /**
     * Encrypts a private key with a password.
     *
     * @param key      the private key
     * @param password the owner's password
     * @return {@code v1:<salt>:<iv>:<ciphertext>} in Base64 parts
     */
    public static String encryptPrivateKey(PrivateKey key, String password) {
        byte[] salt = new byte[SALT_BYTES];
        byte[] iv = new byte[IV_BYTES];
        RANDOM.nextBytes(salt);
        RANDOM.nextBytes(iv);
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, deriveKey(password, salt), new GCMParameterSpec(GCM_TAG_BITS, iv));
            byte[] encrypted = cipher.doFinal(key.getEncoded());
            return String.join(":", ENC_VERSION, B64.encodeToString(salt), B64.encodeToString(iv),
                    B64.encodeToString(encrypted));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Could not encrypt the private key", e);
        }
    }

    /**
     * Decrypts a stored private key.
     *
     * @param stored   value of {@code users.private_key_enc}
     * @param password the owner's password
     * @return the private key, or null if the password is wrong or the value is damaged
     */
    public static PrivateKey decryptPrivateKey(String stored, String password) {
        if (stored == null || password == null) {
            return null;
        }
        String[] parts = stored.split(":");
        if (parts.length != 4 || !ENC_VERSION.equals(parts[0])) {
            return null;
        }
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, deriveKey(password, B64D.decode(parts[1])),
                    new GCMParameterSpec(GCM_TAG_BITS, B64D.decode(parts[2])));
            byte[] pkcs8 = cipher.doFinal(B64D.decode(parts[3]));          // GCM also checks integrity
            return KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(pkcs8));
        } catch (GeneralSecurityException | IllegalArgumentException e) {
            return null;
        }
    }

    /** PBKDF2 turns the password into a 256-bit AES key. */
    private static SecretKeySpec deriveKey(String password, byte[] salt) throws GeneralSecurityException {
        PBEKeySpec spec = new PBEKeySpec(password.toCharArray(), salt, KDF_ITERATIONS, 256);
        try {
            byte[] keyBytes = SecretKeyFactory.getInstance(KDF_ALGORITHM).generateSecret(spec).getEncoded();
            return new SecretKeySpec(keyBytes, "AES");
        } finally {
            spec.clearPassword();
        }
    }
}
