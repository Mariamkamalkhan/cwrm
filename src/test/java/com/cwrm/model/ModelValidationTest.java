package com.cwrm.model;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Edge-case tests for the domain model: contact-detail updates, the
 * request lifecycle and the Builder's validation of mandatory fields.
 */
class ModelValidationTest {

    private Resident newResident() {
        return new Resident("RES001", "Test Resident", "resident@example.com", "0123456789");
    }

    private PickupRequestBuilder validBuilder() {
        return new PickupRequestBuilder()
                .setRequestId("REQ001")
                .setResident(newResident())
                .setWasteType("Plastic")
                .setPickupAddress("Petaling Jaya")
                .setPreferredDate(LocalDate.now().plusDays(1));
    }

    // Test 1 - assertAll: all three setters update the user's details
    @Test
    void setContactDetails_newValues_updatesUser() {
        Resident resident = newResident();
        resident.setFullName("New Name");
        resident.setEmail("new@example.com");
        resident.setPhoneNumber("0199999999");

        assertAll("updated contact details",
                () -> assertEquals("New Name", resident.getFullName()),
                () -> assertEquals("new@example.com", resident.getEmail()),
                () -> assertEquals("0199999999", resident.getPhoneNumber())
        );
    }

    // Test 2 - @ParameterizedTest: zero or negative points are rejected
    @ParameterizedTest
    @CsvSource({"0", "-5"})
    void addRewardPoints_nonPositivePoints_throwsIllegalArgumentException(int points) {
        Resident resident = newResident();
        assertThrows(IllegalArgumentException.class,
                () -> resident.addRewardPoints(points));
    }

    // Test 3 - a request cannot be assigned to no collector
    @Test
    void assignCollector_nullCollector_throwsIllegalArgumentException() {
        PickupRequest request = validBuilder().build();
        assertThrows(IllegalArgumentException.class,
                () -> request.assignCollector(null));
    }

    // Test 4 - a pending request can be cancelled
    @Test
    void cancelRequest_pendingRequest_setsStatusCancelled() {
        PickupRequest request = validBuilder().build();
        request.cancelRequest();
        assertEquals(CollectionStatus.CANCELLED, request.getStatus());
    }

    // Test 5 - the Builder rejects a request with no resident
    @Test
    void build_missingResident_throwsIllegalArgumentException() {
        PickupRequestBuilder builder = validBuilder().setResident(null);
        assertThrows(IllegalArgumentException.class, builder::build);
    }

    // Test 6 - the Builder rejects a request with no preferred date
    @Test
    void build_missingPreferredDate_throwsIllegalArgumentException() {
        PickupRequestBuilder builder = validBuilder().setPreferredDate(null);
        assertThrows(IllegalArgumentException.class, builder::build);
    }

    // Test 7 - the Builder rejects a preferred date in the past
    @Test
    void build_pastPreferredDate_throwsIllegalArgumentException() {
        PickupRequestBuilder builder =
                validBuilder().setPreferredDate(LocalDate.now().minusDays(1));
        assertThrows(IllegalArgumentException.class, builder::build);
    }
}