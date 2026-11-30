package com.cwrm.api;

/**
 * Signals that an address lookup failed. The message is always written
 * for the end user, so the GUI can show it as it is and never has to
 * display a Java stack trace.
 */
public class AddressLookupException extends Exception {

    private static final long serialVersionUID = 1L;

    /**
     * Creates an exception with a user-friendly message.
     *
     * @param userMessage text that is safe to show to the user
     */
    public AddressLookupException(String userMessage) {
        super(userMessage);
    }

    /**
     * Creates an exception with a user-friendly message and a cause.
     *
     * @param userMessage text that is safe to show to the user
     * @param cause       the underlying technical problem
     */
    public AddressLookupException(String userMessage, Throwable cause) {
        super(userMessage, cause);
    }
}
