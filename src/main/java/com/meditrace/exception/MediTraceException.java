package com.meditrace.exception;

/**
 * Base class of every application-specific exception in MediTrace.
 *
 * <p>It is a <b>checked</b> exception on purpose: callers (servlets, services) are forced by
 * the compiler to decide how to handle data, security and tamper problems instead of
 * silently letting them bubble up as generic runtime errors.
 *
 * <p>Hierarchy:
 * <pre>
 * MediTraceException
 *  ├── DataAccessException        (JDBC / SQL failures)
 *  ├── TamperDetectedException    (hash or chain-link mismatch)
 *  ├── ProductNotFoundException   (unknown pack code)
 *  ├── UnauthorizedException      (wrong role for a page / action)
 *  └── AuthenticationException    (bad login / registration data)
 * </pre>
 */
public class MediTraceException extends Exception {

    private static final long serialVersionUID = 1L;

    /**
     * Creates the exception.
     *
     * @param message a message that is safe to show to the user
     */
    public MediTraceException(String message) {
        super(message);
    }

    /**
     * Creates the exception with an underlying cause.
     *
     * @param message a message that is safe to show to the user
     * @param cause   the original exception
     */
    public MediTraceException(String message, Throwable cause) {
        super(message, cause);
    }
}
