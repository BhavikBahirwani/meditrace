package com.meditrace.util;

/**
 * Names and settings shared across servlets, filters and the listener, kept in one place
 * so a typo in an attribute name cannot silently break the app.
 */
public final class AppConstants {

    private AppConstants() {
        // no instances
    }

    // ---- HttpSession attributes
    /** The logged-in {@link com.meditrace.model.User}. */
    public static final String SESSION_USER = "currentUser";
    /** One-time success / info message shown after a redirect. */
    public static final String SESSION_FLASH = "flash";
    /** Style of the flash message: {@link #FLASH_OK}, {@link #FLASH_ERROR} or {@link #FLASH_INFO}. */
    public static final String SESSION_FLASH_TYPE = "flashType";
    /** Flash style for a completed action (green). */
    public static final String FLASH_OK = "ok";
    /** Flash style for a rejected action (red). */
    public static final String FLASH_ERROR = "error";
    /** Flash style for neutral information (purple). */
    public static final String FLASH_INFO = "info";
    /** The {@link com.meditrace.model.Report} just filed, shown once on the thank-you page. */
    public static final String SESSION_REPORT_THANKS = "reportThanks";

    // ---- ServletContext attributes (application-wide singletons created by the listener)
    public static final String CTX_BLOCKCHAIN = "meditrace.blockchain";
    public static final String CTX_MINER = "meditrace.miner";
    public static final String CTX_VALIDATOR = "meditrace.validator";
    public static final String CTX_STARTUP_ERROR = "meditrace.startupError";

    // ---- Blockchain settings
    public static final int POW_DIFFICULTY = 2;
    /** Full-chain audit interval: every 2 minutes. */
    public static final long VALIDATOR_INTERVAL_SECONDS = 120;

    // ---- Business limits
    public static final int MAX_PACKS_PER_BATCH = 500;
    public static final int SESSION_TIMEOUT_MINUTES = 30;

    // ---- JSP locations (inside WEB-INF so they cannot be opened directly)
    public static final String JSP_DIR = "/WEB-INF/jsp/";
}
