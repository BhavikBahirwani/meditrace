package com.meditrace.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests for {@link PackCodeGenerator}: format and uniqueness of generated pack codes.
 */
class PackCodeGeneratorTest {

    @RepeatedTest(5)
    @DisplayName("a generated code has the printed format and passes validation")
    void format() {
        String code = PackCodeGenerator.generate("B1023");
        assertTrue(code.startsWith("MT-B1023-"), code);
        assertEquals(15, code.length());
        assertTrue(ValidationUtil.isValidPackCode(code), code);
    }

    @Test
    @DisplayName("a full batch (500 packs) gets exactly 500 distinct codes")
    void uniqueWithinBatch() {
        Set<String> codes = PackCodeGenerator.generateUnique("B2000", 500);
        assertEquals(500, codes.size());
        assertTrue(codes.stream().allMatch(c -> c.startsWith("MT-B2000-")));
    }

    @Test
    @DisplayName("codes are unpredictable: 2,000 independent draws practically never repeat")
    void randomAcrossCalls() {
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < 2_000; i++) {
            seen.add(PackCodeGenerator.generate("B1"));
        }
        // 16.7 million possible suffixes: more than a handful of repeats would mean a weak generator.
        assertTrue(seen.size() > 1_995, "too many repeated codes: " + (2_000 - seen.size()));
    }

    @Test
    @DisplayName("asking for zero codes returns an empty set")
    void zero() {
        assertTrue(PackCodeGenerator.generateUnique("B1023", 0).isEmpty());
    }
}
