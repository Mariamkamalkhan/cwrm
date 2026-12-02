package com.cwrm.controller;

import com.cwrm.api.AddressResult;
import java.util.List;

/**
 * What the booking screen needs after an address search: the matches, a message to display and a status that decides how it is shown. */
public final class AddressSearchOutcome {

    /** How the search ended. */
    public enum Status {
        /** One or more matches were found. */
        FOUND,
        /** The service answered but nothing matched. */
        NO_MATCH,
        /** The service was unavailable; last known results are shown. */
        LAST_KNOWN,
        /** The search failed and there is nothing to show. */
        ERROR
    }

    private final Status status;
    private final List<AddressResult> results;
    private final String message;

    /** Creates an outcome.
     * @param status  how the search ended
     * @param results the matches (may be empty)
     * @param message text to show the user */
    public AddressSearchOutcome(Status status, List<AddressResult> results,
                                String message) {
        this.status = status;
        this.results = List.copyOf(results);
        this.message = message;
    }

    /** @return how the search ended */
    public Status getStatus() {
        return status;
    }

    /** @return the matches, never null */
    public List<AddressResult> getResults() {
        return results;
    }

    /** @return the message to show the user */
    public String getMessage() {
        return message;
    }
}
