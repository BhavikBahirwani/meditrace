package com.meditrace.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Tests for {@link DateUtil}: Indian-style formatting in IST.
 */
class DateUtilTest {

    @Test
    @DisplayName("dates, date-times and month-year are formatted for Indian readers")
    void formats() {
        assertEquals("05 Aug 2026", DateUtil.formatDate(LocalDate.of(2026, 8, 5)));
        assertEquals("05 Aug 2026, 04:20 PM", DateUtil.formatDateTime(LocalDateTime.of(2026, 8, 5, 16, 20)));
        assertEquals("05 Aug 2026, 09:05 AM", DateUtil.formatDateTime(LocalDateTime.of(2026, 8, 5, 9, 5)));
        assertEquals("Mar 2028", DateUtil.formatMonthYear(LocalDate.of(2028, 3, 31)));
    }

    @Test
    @DisplayName("missing values become empty text instead of 'null'")
    void nulls() {
        assertEquals("", DateUtil.formatDate(null));
        assertEquals("", DateUtil.formatDateTime(null));
        assertEquals("", DateUtil.formatMonthYear(null));
    }

    @Test
    @DisplayName("block timestamps (UTC epoch millis) are shown in IST, +05:30")
    void epochMillisInIst() {
        long utcNoon = LocalDateTime.of(2026, 12, 11, 12, 0).toInstant(ZoneOffset.UTC).toEpochMilli();
        assertEquals("11 Dec 2026, 05:30 PM", DateUtil.formatEpochMillis(utcNoon));
        assertEquals("Asia/Kolkata", DateUtil.IST.getId());
    }
}
