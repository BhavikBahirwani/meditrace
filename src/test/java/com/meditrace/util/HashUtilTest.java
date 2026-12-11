package com.meditrace.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

/**
 * Tests for {@link HashUtil}.
 */
class HashUtilTest {

    @Test
    @DisplayName("SHA-256 matches the published test vector")
    void sha256Vector() {
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", HashUtil.sha256Hex("abc"));
    }

    @Test
    @DisplayName("pack-list fingerprints ignore order but notice any added or removed code")
    void fingerprintCodes() {
        String ab = HashUtil.fingerprintCodes(List.of("MT-B1-AAAAAA", "MT-B1-BBBBBB"));
        assertEquals(ab, HashUtil.fingerprintCodes(List.of("MT-B1-BBBBBB", "MT-B1-AAAAAA")));
        assertNotEquals(ab, HashUtil.fingerprintCodes(List.of("MT-B1-AAAAAA")));
        assertEquals(HashUtil.fingerprintCodes(List.of()), HashUtil.fingerprintCodes(null));
    }
}
