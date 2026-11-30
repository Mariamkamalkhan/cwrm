package com.cwrm.api;

import java.io.IOException;
import java.net.URI;

/**
 * Sends one HTTP GET request. AddressLookupClient depends on this
 * interface (Dependency Inversion), so unit tests can supply a fake that
 * returns 404, 500 or a network failure without touching the internet.
 */
public interface HttpTransport {

    /**
     * Sends a GET request.
     *
     * @param uri the full request URI
     * @return the status code and body of the response
     * @throws IOException if the server cannot be reached or times out
     */
    HttpReply get(URI uri) throws IOException;
}
