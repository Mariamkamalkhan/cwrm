package com.cwrm.api;

import com.google.gson.annotations.SerializedName;

/**
 * Shape of one element in the JSON array returned by Nominatim's
 * {@code /search} endpoint. Gson fills these fields directly; only the
 * three values CWRM needs are declared, so extra fields are ignored.
 * Package-private: the rest of the system only sees {@link AddressResult}.
 */
final class NominatimPlace {

    @SerializedName("display_name")
    String displayName;

    @SerializedName("lat")
    String latitude;

    @SerializedName("lon")
    String longitude;
}
