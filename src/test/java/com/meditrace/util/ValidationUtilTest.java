package com.meditrace.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests for {@link ValidationUtil}: the server-side rules behind every form.
 */
class ValidationUtilTest {

    @Test
    @DisplayName("customer input is normalised to the printed code format")
    void normalisesPackCodes() {
        assertEquals("MT-B1023-7F3A9C", ValidationUtil.normalisePackCode("  mt-b1023-7f3a9c "));
        assertEquals("MT-B1023-7F3A9C", ValidationUtil.normalisePackCode("MT-B1023 -7F3A 9C"));
        assertEquals("", ValidationUtil.normalisePackCode(null));
    }

    @ParameterizedTest
    @ValueSource(strings = {"MT-B1023-7F3A9C", "MT-B0991-A96F09", "MT-AB-000000"})
    @DisplayName("valid pack codes are accepted")
    void validPackCodes(String code) {
        assertTrue(ValidationUtil.isValidPackCode(code));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "MT-B1023-7F3A9", "MT-B1023-7F3A9G", "XX-B1023-7F3A9C", "MT-b1023-7F3A9C",
            "MT-B1023-7F3A9C'--"})
    @DisplayName("malformed pack codes (incl. injection attempts) are rejected")
    void invalidPackCodes(String code) {
        assertFalse(ValidationUtil.isValidPackCode(code));
    }

    @Test
    @DisplayName("username, email, password and batch number rules")
    void fieldRules() {
        assertTrue(ValidationUtil.isValidUsername("sharma.med_01"));
        assertFalse(ValidationUtil.isValidUsername("ab"));
        assertFalse(ValidationUtil.isValidUsername("has space"));
        assertFalse(ValidationUtil.isValidUsername(null));
        assertTrue(ValidationUtil.isValidEmail("qa@xyzpharma.in"));
        assertFalse(ValidationUtil.isValidEmail("qa@xyzpharma"));
        assertFalse(ValidationUtil.isValidEmail("a".repeat(120) + "@x.in"));
        assertTrue(ValidationUtil.isValidPassword("demo1234"));
        assertFalse(ValidationUtil.isValidPassword("short"));
        assertFalse(ValidationUtil.isValidPassword("x".repeat(129)));
        assertTrue(ValidationUtil.isValidBatchNo("B1023"));
        assertFalse(ValidationUtil.isValidBatchNo("b-1023"));
    }

    @Test
    @DisplayName("blank handling and truncation")
    void blankAndTruncate() {
        assertTrue(ValidationUtil.isBlank("   "));
        assertTrue(ValidationUtil.isBlank(null));
        assertFalse(ValidationUtil.isBlank(" x "));
        assertNull(ValidationUtil.clean("  "));
        assertEquals("Delhi", ValidationUtil.clean("  Delhi "));
        assertEquals("abc", ValidationUtil.truncate("abcdef", 3));
        assertEquals("ab", ValidationUtil.truncate("ab", 3));
        assertNull(ValidationUtil.truncate(null, 3));
    }
}
