package com.cwrm.controller;

/** Signals that a user's input or action is not allowed. The message is written for the end user, so a View can show it directly and never has to display a stack trace. */
public class ValidationException extends Exception {

    private static final long serialVersionUID = 1L;

    /** Creates an exception with a message for the user.
     * @param userMessage text to show to the user */
    public ValidationException(String userMessage) {
        super(userMessage);
    }
}
