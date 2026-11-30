package com.cwrm.api;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.LongSupplier;

/**
 * Looks up addresses with the OpenStreetMap Nominatim search API
 * ({@code https://nominatim.openstreetmap.org/search}) and parses the
 * JSON response with Gson.
 *
 * Single Responsibility: this class only turns a text query into
 * {@link AddressResult}s. It knows nothing about pickups or the GUI.
 *
 * Graceful degradation: every successful search is cached. If a later
 * search for the same text fails, the last known results are returned
 * and {@link #isLastResultFromCache()} reports it.
 *
 * Nominatim policy: at most one request per second, so searches made
 * too quickly are refused before any request is sent.
 */
public class AddressLookupClient {

    /** Production endpoint of the Nominatim search API. */
    public static final String DEFAULT_BASE_URL =
            "https://nominatim.openstreetmap.org/search";

    private static final String COUNTRY_CODE = "my";
    private static final int MAX_RESULTS = 5;
    private static final long MIN_INTERVAL_MILLIS = 1000;
    private static final int HTTP_OK_MIN = 200;
    private static final int HTTP_OK_MAX = 299;
    private static final int HTTP_NOT_FOUND = 404;
    private static final int HTTP_TOO_MANY_REQUESTS = 429;
    private static final int HTTP_SERVER_ERROR_MIN = 500;

    private final String baseUrl;
    private final HttpTransport transport;
    private final LongSupplier clockMillis;
    private final Gson gson = new Gson();
    private final Map<String, List<AddressResult>> cache = new HashMap<>();

    private long lastRequestMillis;
    private boolean lastResultFromCache;

    /**
     * Creates a client that calls the real Nominatim service.
     */
    public AddressLookupClient() {
        this(DEFAULT_BASE_URL, new JavaHttpTransport(), System::currentTimeMillis);
    }

    /**
     * Creates a client with injected collaborators (used by tests).
     *
     * @param baseUrl     the search endpoint URL
     * @param transport   sends the HTTP request
     * @param clockMillis supplies the current time in milliseconds
     * @throws IllegalArgumentException if any argument is null
     */
    public AddressLookupClient(String baseUrl, HttpTransport transport,
                               LongSupplier clockMillis) {
        if (baseUrl == null || transport == null || clockMillis == null) {
            throw new IllegalArgumentException("Client dependencies cannot be null.");
        }
        this.baseUrl = baseUrl;
        this.transport = transport;
        this.clockMillis = clockMillis;
        this.lastRequestMillis = clockMillis.getAsLong() - MIN_INTERVAL_MILLIS;
    }

    /**
     * Searches for addresses matching the query.
     *
     * @param query the address text to look up
     * @return up to five matching addresses (empty if none match)
     * @throws IllegalArgumentException if query is null or blank
     * @throws AddressLookupException   with a user-friendly message if the
     *                                  search fails and nothing is cached
     */
    public List<AddressResult> search(String query) throws AddressLookupException {
        String key = normalise(query);
        enforceRateLimit();
        lastResultFromCache = false;
        try {
            List<AddressResult> results = fetch(query.trim());
            cache.put(key, results);
            return results;
        } catch (AddressLookupException failure) {
            return cachedOrRethrow(key, failure);
        }
    }

    /**
     * Tells whether the most recent {@link #search(String)} returned
     * last-known data because the service could not be reached.
     *
     * @return true if the results came from the cache
     */
    public boolean isLastResultFromCache() {
        return lastResultFromCache;
    }

    private String normalise(String query) {
        if (query == null || query.isBlank()) {
            throw new IllegalArgumentException("Address query cannot be empty.");
        }
        return query.trim().toLowerCase(Locale.ROOT);
    }

    private void enforceRateLimit() throws AddressLookupException {
        long now = clockMillis.getAsLong();
        if (now - lastRequestMillis < MIN_INTERVAL_MILLIS) {
            throw new AddressLookupException(
                    "Please wait a moment before searching again.");
        }
        lastRequestMillis = now;
    }

    private List<AddressResult> fetch(String query) throws AddressLookupException {
        HttpReply reply;
        try {
            reply = transport.get(buildUri(query));
        } catch (IOException e) {
            throw new AddressLookupException(
                    "Cannot reach the address service. Check your internet connection.", e);
        }
        checkStatus(reply.getStatusCode());
        return parse(reply.getBody());
    }

    private URI buildUri(String query) {
        String encoded = URLEncoder.encode(query, StandardCharsets.UTF_8);
        return URI.create(baseUrl + "?q=" + encoded + "&format=jsonv2"
                + "&countrycodes=" + COUNTRY_CODE + "&limit=" + MAX_RESULTS);
    }

    private void checkStatus(int status) throws AddressLookupException {
        if (status >= HTTP_OK_MIN && status <= HTTP_OK_MAX) {
            return;
        }
        if (status == HTTP_NOT_FOUND) {
            throw new AddressLookupException(
                    "The address service could not be found. Please type the address manually.");
        }
        if (status == HTTP_TOO_MANY_REQUESTS) {
            throw new AddressLookupException(
                    "Too many address searches. Please wait a moment and try again.");
        }
        if (status >= HTTP_SERVER_ERROR_MIN) {
            throw new AddressLookupException(
                    "The address service is having problems right now. Please try again later.");
        }
        throw new AddressLookupException("The address service gave an unexpected reply (code "
                + status + "). Please type the address manually.");
    }

    private List<AddressResult> parse(String json) throws AddressLookupException {
        try {
            NominatimPlace[] places = gson.fromJson(json, NominatimPlace[].class);
            if (places == null) {
                throw new JsonParseException("Empty response.");
            }
            return toResults(places);
        } catch (JsonParseException | IllegalArgumentException e) {
            throw new AddressLookupException(
                    "The address service sent data that could not be read. "
                            + "Please type the address manually.", e);
        }
    }

    private List<AddressResult> toResults(NominatimPlace[] places) {
        List<AddressResult> results = new ArrayList<>();
        for (NominatimPlace place : places) {
            if (place == null || place.latitude == null || place.longitude == null) {
                throw new JsonParseException("Place is missing coordinates.");
            }
            results.add(new AddressResult(place.displayName,
                    Double.parseDouble(place.latitude),
                    Double.parseDouble(place.longitude)));
        }
        return results;
    }

    private List<AddressResult> cachedOrRethrow(String key, AddressLookupException failure)
            throws AddressLookupException {
        List<AddressResult> cached = cache.get(key);
        if (cached == null) {
            throw failure;
        }
        lastResultFromCache = true;
        return cached;
    }
}
