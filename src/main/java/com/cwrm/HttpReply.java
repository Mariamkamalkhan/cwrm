package com.cwrm.api;

/**
 * The status code and body of an HTTP response, kept separate from
 * java.net.http so the rest of the system (and the tests) never depend
 * on the real network.
 */
public final class HttpReply {

    private final int statusCode;
    private final String body;

    /**
     * Creates a reply.
     *
     * @param statusCode the HTTP status code, for example 200 or 404
     * @param body       the response body (empty string if none)
     */
    public HttpReply(int statusCode, String body) {
        this.statusCode = statusCode;
        this.body = body == null ? "" : body;
    }

    /**
     * @return the HTTP status code
     */
    public int getStatusCode() {
        return statusCode;
    }

    /**
     * @return the response body, never null
     */
    public String getBody() {
        return body;
    }
}
