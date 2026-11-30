package com.cwrm.api;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

/**
 * Real {@link HttpTransport} built on Java's built-in
 * {@link java.net.http.HttpClient}.
 *
 * Nominatim's usage policy requires every application to send its own
 * identifying User-Agent header, so one is attached to every request.
 */
public class JavaHttpTransport implements HttpTransport {

    private static final String USER_AGENT = "CWRM-CSC61204-StudentProject/1.0";
    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(5);
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(10);

    private final HttpClient client = HttpClient.newBuilder()
            .connectTimeout(CONNECT_TIMEOUT)
            .build();

    /**
     * Sends a GET request with the application's User-Agent.
     *
     * @param uri the full request URI
     * @return the status code and body of the response
     * @throws IOException if the server cannot be reached or times out
     */
    @Override
    public HttpReply get(URI uri) throws IOException {
        HttpRequest request = HttpRequest.newBuilder(uri)
                .timeout(REQUEST_TIMEOUT)
                .header("User-Agent", USER_AGENT)
                .header("Accept", "application/json")
                .GET()
                .build();
        try {
            HttpResponse<String> response =
                    client.send(request, HttpResponse.BodyHandlers.ofString());
            return new HttpReply(response.statusCode(), response.body());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Request was interrupted.", e);
        }
    }
}
