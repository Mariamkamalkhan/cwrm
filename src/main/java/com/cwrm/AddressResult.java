package com.cwrm.api;

/**
 * One address returned by the OpenStreetMap Nominatim search service.
 *
 * Immutable: the values are set once from the parsed JSON response and
 * never change, so results can be cached and shared safely.
 */
public final class AddressResult {

    private final String displayName;
    private final double latitude;
    private final double longitude;

    /**
     * Creates an address result.
     *
     * @param displayName the full, human-readable address
     * @param latitude    the latitude in decimal degrees
     * @param longitude   the longitude in decimal degrees
     * @throws IllegalArgumentException if displayName is null or blank
     */
    public AddressResult(String displayName, double latitude, double longitude) {
        if (displayName == null || displayName.isBlank()) {
            throw new IllegalArgumentException("Display name is required.");
        }
        this.displayName = displayName;
        this.latitude = latitude;
        this.longitude = longitude;
    }

    /**
     * @return the full, human-readable address
     */
    public String getDisplayName() {
        return displayName;
    }

    /**
     * @return the latitude in decimal degrees
     */
    public double getLatitude() {
        return latitude;
    }

    /**
     * @return the longitude in decimal degrees
     */
    public double getLongitude() {
        return longitude;
    }

    /**
     * Returns the address text so a list or combo box can show it directly.
     *
     * @return the display name
     */
    @Override
    public String toString() {
        return displayName;
    }
}
