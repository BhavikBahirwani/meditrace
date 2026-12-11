package com.meditrace.util;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Input validation and normalisation shared by the servlets.
 * Server-side validation is mandatory: HTML {@code required} attributes can be bypassed.
 */
public final class ValidationUtil {

    /** 3-30 characters: letters, digits, dot, underscore, hyphen. */
    private static final Pattern USERNAME = Pattern.compile("^[a-zA-Z0-9._-]{3,30}$");
    private static final Pattern EMAIL = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]{2,}$");
    /** e.g. MT-B1023-7F3A9C : prefix, batch number, 6 hex characters. */
    private static final Pattern PACK_CODE = Pattern.compile("^MT-[A-Z0-9]{2,20}-[0-9A-F]{6}$");
    /** e.g. B1023 */
    private static final Pattern BATCH_NO = Pattern.compile("^[A-Z0-9]{2,20}$");

    public static final int MIN_PASSWORD_LENGTH = 8;

    private ValidationUtil() {
        // no instances
    }

    /**
     * Checks for null, empty or whitespace-only text.
     *
     * @param s the text
     * @return true if there is nothing to use
     */
    public static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }

    /** Trims, and turns blank into null. */
    public static String clean(String s) {
        return isBlank(s) ? null : s.trim();
    }

    /**
     * Checks the username rule (3-30 letters, digits, dot, underscore, hyphen).
     *
     * @param s the username
     * @return true if valid
     */
    public static boolean isValidUsername(String s) {
        return s != null && USERNAME.matcher(s).matches();
    }

    /**
     * Checks the basic shape of an email address (max 120 characters).
     *
     * @param s the address
     * @return true if valid
     */
    public static boolean isValidEmail(String s) {
        return s != null && s.length() <= 120 && EMAIL.matcher(s).matches();
    }

    /**
     * Checks the password length rule.
     *
     * @param s the password
     * @return true if between the minimum and 128 characters
     */
    public static boolean isValidPassword(String s) {
        return s != null && s.length() >= MIN_PASSWORD_LENGTH && s.length() <= 128;
    }

    /**
     * Normalises what a customer typed or scanned: trims, upper-cases, removes spaces.
     * "mt-b1023-7f3a9c " becomes "MT-B1023-7F3A9C".
     */
    public static String normalisePackCode(String raw) {
        if (raw == null) {
            return "";
        }
        return raw.trim().replace(" ", "").toUpperCase(Locale.ROOT);
    }

    /**
     * Checks the printed code format, e.g. MT-B1023-7F3A9C.
     *
     * @param s a normalised code
     * @return true if valid
     */
    public static boolean isValidPackCode(String s) {
        return s != null && PACK_CODE.matcher(s).matches();
    }

    /**
     * Checks the batch number format, e.g. B1023.
     *
     * @param s the batch number
     * @return true if valid
     */
    public static boolean isValidBatchNo(String s) {
        return s != null && BATCH_NO.matcher(s).matches();
    }

    /** Cuts a string to a maximum length (for columns like user_agent). */
    public static String truncate(String s, int max) {
        return (s == null || s.length() <= max) ? s : s.substring(0, max);
    }
}
