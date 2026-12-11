package com.meditrace.exception;

/**
 * Thrown when login fails (wrong username / password, too many attempts) or when
 * registration data is invalid. The message is safe to show to the user.
 */
public class AuthenticationException extends MediTraceException {

    private static final long serialVersionUID = 1L;

    /**
     * Creates the exception.
     *
     * @param message text that is safe to show on the login / sign-up form
     */
    public AuthenticationException(String message) {
        super(message);
    }
}
