package com.meditrace.exception;

/**
 * Thrown by the DAO layer when a database operation fails.
 *
 * <p>Wraps the low-level {@link java.sql.SQLException} so that upper layers (services,
 * servlets) never depend on JDBC classes directly - an example of exception translation.
 */
public class DataAccessException extends MediTraceException {

    private static final long serialVersionUID = 1L;

    /**
     * Creates the exception.
     *
     * @param message what could not be read or written
     */
    public DataAccessException(String message) {
        super(message);
    }

    /**
     * Creates the exception, keeping the JDBC error as its cause.
     *
     * @param message what could not be read or written
     * @param cause   the original {@code SQLException}
     */
    public DataAccessException(String message, Throwable cause) {
        super(message, cause);
    }
}
