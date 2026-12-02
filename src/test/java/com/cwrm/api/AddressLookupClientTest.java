package com.cwrm.api;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.net.URI;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Tests the Nominatim client with a fake HttpTransport, so no test ever calls the real internet. The fake replays saved JSON and failures. */
class AddressLookupClientTest {

    private static final String BASE_URL = "https://example.test/search";
    private static final long SEARCH_GAP_MILLIS = 2000;
    private static final String TWO_PLACES_JSON =
            "[{\"place_id\":1,\"display_name\":\"Jalan SS 2/72, Petaling Jaya, Selangor, Malaysia\","
                    + "\"lat\":\"3.1186\",\"lon\":\"101.6232\"},"
                    + "{\"place_id\":2,\"display_name\":\"Taman Tun, Petaling Jaya, Malaysia\","
                    + "\"lat\":\"3.1000\",\"lon\":\"101.6000\"}]";

    private final long[] now = {0};

    private AddressLookupClient clientReplying(HttpTransport transport) {
        return new AddressLookupClient(BASE_URL, transport, () -> now[0]);
    }

    private AddressLookupClient clientReplying(int status, String body) {
        return clientReplying(uri -> new HttpReply(status, body));
    }

    private void waitOneRealisticGap() {
        now[0] += SEARCH_GAP_MILLIS;
    }

    @Test
    void search_validJson_returnsParsedResults() throws AddressLookupException {
        AddressLookupClient client = clientReplying(200, TWO_PLACES_JSON);

        List<AddressResult> results = client.search("Petaling Jaya");

        assertAll("parsed Nominatim response",
                () -> assertEquals(2, results.size()),
                () -> assertEquals("Jalan SS 2/72, Petaling Jaya, Selangor, Malaysia",
                        results.get(0).getDisplayName()),
                () -> assertEquals(3.1186, results.get(0).getLatitude(), 0.0001),
                () -> assertEquals(101.6232, results.get(0).getLongitude(), 0.0001),
                () -> assertFalse(client.isLastResultFromCache()));
    }

    @Test
    void search_emptyArray_returnsEmptyList() throws AddressLookupException {
        AddressLookupClient client = clientReplying(200, "[]");

        assertTrue(client.search("Nowhere Street").isEmpty());
    }

    @ParameterizedTest
    @ValueSource(strings = {"{not json", "{\"error\":\"unexpected\"}", "null", "[{\"display_name\":\"No coordinates\"}]"})
    void search_unreadableJson_throwsFriendlyException(String badBody) {
        AddressLookupClient client = clientReplying(200, badBody);

        AddressLookupException thrown =
                assertThrows(AddressLookupException.class, () -> client.search("Petaling Jaya"));

        assertTrue(thrown.getMessage().contains("could not be read"));
    }

    @ParameterizedTest
    @CsvSource({
            "404, could not be found",
            "429, Too many address searches",
            "500, having problems",
            "503, having problems",
            "418, unexpected reply"
    })
    void search_errorStatus_throwsFriendlyMessage(int status, String expectedText) {
        AddressLookupClient client = clientReplying(status, "");

        AddressLookupException thrown =
                assertThrows(AddressLookupException.class, () -> client.search("Petaling Jaya"));

        assertAll("friendly message, never a stack trace",
                () -> assertTrue(thrown.getMessage().contains(expectedText)),
                () -> assertFalse(thrown.getMessage().contains("Exception")),
                () -> assertFalse(thrown.getMessage().contains("java.")));
    }

    @Test
    void search_networkFailureAfterEarlierSuccess_returnsLastKnownData() throws AddressLookupException {
        boolean[] online = {true};
        AddressLookupClient client = clientReplying(uri -> {
            if (!online[0]) {
                throw new IOException("Network is down");
            }
            return new HttpReply(200, TWO_PLACES_JSON);
        });
        client.search("Petaling Jaya");
        online[0] = false;
        waitOneRealisticGap();

        List<AddressResult> results = client.search("  petaling JAYA ");

        assertAll("last known data is used",
                () -> assertEquals(2, results.size()),
                () -> assertTrue(client.isLastResultFromCache()));
    }

    @Test
    void search_networkFailureWithNothingCached_throwsFriendlyException() {
        AddressLookupClient client = clientReplying(uri -> {
            throw new IOException("Network is down");
        });

        AddressLookupException thrown =
                assertThrows(AddressLookupException.class, () -> client.search("Petaling Jaya"));

        assertTrue(thrown.getMessage().contains("Cannot reach the address service"));
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "   ", "\t"})
    void search_blankQuery_throwsIllegalArgumentException(String query) {
        AddressLookupClient client = clientReplying(200, "[]");

        assertThrows(IllegalArgumentException.class, () -> client.search(query));
    }

    @Test
    void search_secondSearchWithinOneSecond_isRefusedBeforeSending() throws AddressLookupException {
        int[] requestsSent = {0};
        AddressLookupClient client = clientReplying(uri -> {
            requestsSent[0]++;
            return new HttpReply(200, "[]");
        });
        client.search("first");

        AddressLookupException thrown =
                assertThrows(AddressLookupException.class, () -> client.search("second"));

        assertAll("rate limit respected",
                () -> assertTrue(thrown.getMessage().contains("wait a moment")),
                () -> assertEquals(1, requestsSent[0]));
    }

    @Test
    void search_anyQuery_sendsEncodedMalaysiaFilteredRequest() throws AddressLookupException {
        URI[] sent = new URI[1];
        AddressLookupClient client = clientReplying(uri -> {
            sent[0] = uri;
            return new HttpReply(200, "[]");
        });

        client.search("Jalan SS 2, PJ");

        String url = sent[0].toString();
        assertAll("request parameters",
                () -> assertTrue(url.startsWith(BASE_URL + "?q=Jalan+SS+2%2C+PJ")),
                () -> assertTrue(url.contains("countrycodes=my")),
                () -> assertTrue(url.contains("format=jsonv2")));
    }

    @Test
    void constructor_nullTransport_throwsIllegalArgumentException() {
        assertThrows(IllegalArgumentException.class,
                () -> new AddressLookupClient(BASE_URL, null, () -> 0L));
    }
}
