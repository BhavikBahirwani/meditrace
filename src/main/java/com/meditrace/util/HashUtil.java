package com.meditrace.util;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HexFormat;
import java.util.List;

/**
 * SHA-256 helper used for block hashes and record fingerprints.
 * <p>
 * Utility class: {@code final} with a private constructor, only static methods.
 */
public final class HashUtil {

    private HashUtil() {
        // no instances
    }

    /**
     * Order-independent fingerprint of a set of pack codes: the codes are sorted, joined
     * with commas and hashed. Used for the pack list sealed in a HANDOVER block (and in the
     * same way inside {@code Batch.computeHash}).
     *
     * @param codes pack codes in any order (null is treated as empty)
     * @return 64-character hex SHA-256 digest
     */
    public static String fingerprintCodes(Collection<String> codes) {
        List<String> sorted = new ArrayList<>(codes == null ? List.of() : codes);
        sorted.sort(null);
        return sha256Hex(String.join(",", sorted));
    }

    /**
     * Hashes text with SHA-256.
     *
     * @param input any text (encoded as UTF-8 before hashing)
     * @return lowercase hex SHA-256 digest, always 64 characters
     */
    public static String sha256Hex(String input) {
        try {
            // MessageDigest is not thread-safe, so a new instance is created per call.
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(input.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            // Every Java platform is required to support SHA-256, so this cannot happen.
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }
}
