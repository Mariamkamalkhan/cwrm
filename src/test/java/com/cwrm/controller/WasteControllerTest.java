package com.cwrm.controller;

import com.cwrm.api.AddressLookupClient;
import com.cwrm.api.HttpReply;
import com.cwrm.controller.AddressSearchOutcome.Status;
import com.cwrm.model.CollectionStatus;
import com.cwrm.model.PickupRequest;
import com.cwrm.model.Resident;
import com.cwrm.model.WasteCollector;
import com.cwrm.service.CollectionService;
import com.cwrm.strategy.MaterialRewardStrategy;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.time.LocalDate;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/** Tests the Controller together with the real model and service layer (an integration-style test) and a fake address service. */
class WasteControllerTest {

    private static final String TOMORROW = LocalDate.now().plusDays(1).toString();

    private WasteController controller;
    private Resident resident;
    private WasteCollector collector;

    @BeforeEach
    void setUp() {
        AddressLookupClient offlineClient = new AddressLookupClient(
                "https://example.test/search",
                uri -> {
                    throw new IOException("offline");
                },
                () -> 0L);
        controller = new WasteController(new RequestStore(),
                new CollectionService(new MaterialRewardStrategy()), offlineClient);
        resident = (Resident) controller.getUsers().get(0);
        collector = controller.getCollectors().get(0);
    }

    private PickupRequest bookPlastic() throws ValidationException {
        return controller.submitBooking(resident, "Plastic", "Bottles",
                "1 Jalan SS 2/72, Petaling Jaya", TOMORROW);
    }

    private PickupRequest bookAndAssign() throws ValidationException {
        PickupRequest request = bookPlastic();
        controller.assignCollector(request, collector);
        return request;
    }

    @Test
    void submitBooking_validInput_createsStoredPendingRequest() throws ValidationException {
        PickupRequest request = bookPlastic();

        assertAll("new booking",
                () -> assertEquals("REQ001", request.getRequestId()),
                () -> assertEquals(CollectionStatus.PENDING, request.getStatus()),
                () -> assertEquals(1, controller.getRequestsFor(resident).size()),
                () -> assertEquals(1, controller.getAllRequests().size()));
    }

    @Test
    void submitBooking_afterFailedAttempt_doesNotSkipRequestId() throws ValidationException {
        assertThrows(ValidationException.class, () -> controller.submitBooking(
                resident, "Plastic", "", "", TOMORROW));

        assertEquals("REQ001", bookPlastic().getRequestId());
    }

    @Test
    void submitBooking_blankDescription_isAcceptedBecauseItIsOptional() {
        assertDoesNotThrow(() -> controller.submitBooking(
                resident, "Glass", "", "1 Jalan SS 2/72", TOMORROW));
    }

    static Stream<Arguments> invalidBookings() {
        return Stream.of(
                Arguments.of("Plastic", "", TOMORROW, "Pickup address is required."),
                Arguments.of("Plastic", "1 Jalan SS 2/72", "05/12/2026", "yyyy-MM-dd"),
                Arguments.of("Plastic", "1 Jalan SS 2/72", "", "yyyy-MM-dd"),
                Arguments.of("Plastic", "1 Jalan SS 2/72", "2000-01-01", "cannot be in the past"),
                Arguments.of("Furniture", "1 Jalan SS 2/72", TOMORROW, "Choose a waste type"),
                Arguments.of(null, "1 Jalan SS 2/72", TOMORROW, "Choose a waste type"));
    }

    @ParameterizedTest
    @MethodSource("invalidBookings")
    void submitBooking_invalidInput_throwsValidationException(
            String wasteType, String address, String date, String expectedText) {
        ValidationException thrown = assertThrows(ValidationException.class,
                () -> controller.submitBooking(resident, wasteType, "", address, date));

        assertTrue(thrown.getMessage().contains(expectedText));
    }

    @Test
    void completeCollection_assignedPlasticRequest_creditsResidentPoints() throws ValidationException {
        PickupRequest request = bookAndAssign();

        int points = controller.completeCollection(request, "2.5");

        assertAll("completed collection",
                () -> assertEquals(7, points),
                () -> assertEquals(CollectionStatus.COMPLETED, request.getStatus()),
                () -> assertEquals(7, resident.getRewardPoints()),
                () -> assertEquals(7, controller.getPointsEarned(request)));
    }

    @Test
    void completeCollection_pendingRequest_throwsValidationException() throws ValidationException {
        PickupRequest request = bookPlastic();

        ValidationException thrown = assertThrows(ValidationException.class,
                () -> controller.completeCollection(request, "2"));

        assertEquals("Only assigned requests can be completed.", thrown.getMessage());
    }

    @ParameterizedTest
    @ValueSource(strings = {"abc", "", "-1", "0", "NaN", "1e999"})
    void completeCollection_invalidWeight_throwsAndLeavesRequestAssigned(String weight)
            throws ValidationException {
        PickupRequest request = bookAndAssign();

        assertThrows(ValidationException.class, () -> controller.completeCollection(request, weight));

        assertEquals(CollectionStatus.ASSIGNED, request.getStatus());
    }

    @Test
    void activateCampaign_tenPointsPerKg_changesPointsAwarded() throws ValidationException {
        PickupRequest request = bookAndAssign();
        controller.activateCampaign("10");

        int points = controller.completeCollection(request, "1");

        assertAll("campaign rule in use",
                () -> assertEquals(10, points),
                () -> assertEquals("Campaign: 10 points per kg", controller.getActiveRuleName()));
    }

    @Test
    void useStandardRules_afterCampaign_restoresMaterialRates() throws ValidationException {
        controller.activateCampaign("10");
        controller.useStandardRules();
        PickupRequest request = bookAndAssign();

        assertEquals(3, controller.completeCollection(request, "1"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"abc", "", "-5", "2.5"})
    void activateCampaign_invalidBonus_throwsValidationException(String bonus) {
        assertThrows(ValidationException.class, () -> controller.activateCampaign(bonus));
    }

    @Test
    void assignCollector_alreadyAssignedRequest_throwsValidationException() throws ValidationException {
        PickupRequest request = bookAndAssign();

        assertThrows(ValidationException.class, () -> controller.assignCollector(request, collector));
    }

    @Test
    void cancelRequest_completedRequest_throwsValidationException() throws ValidationException {
        PickupRequest request = bookAndAssign();
        controller.completeCollection(request, "1");

        assertThrows(ValidationException.class, () -> controller.cancelRequest(request));
    }

    @Test
    void verifyAddress_serviceUnavailable_returnsErrorOutcomeInsteadOfCrashing() throws ValidationException {
        AddressSearchOutcome outcome = controller.verifyAddress("Petaling Jaya");

        assertAll("graceful failure",
                () -> assertEquals(Status.ERROR, outcome.getStatus()),
                () -> assertTrue(outcome.getResults().isEmpty()),
                () -> assertTrue(outcome.getMessage().contains("Cannot reach")));
    }

    @Test
    void verifyAddress_successfulSearch_returnsFoundOutcome() throws ValidationException {
        AddressLookupClient onlineClient = new AddressLookupClient("https://example.test/search",
                uri -> new HttpReply(200,
                        "[{\"display_name\":\"Petaling Jaya, Selangor, Malaysia\",\"lat\":\"3.1\",\"lon\":\"101.6\"}]"),
                () -> 0L);
        WasteController onlineController = new WasteController(new RequestStore(),
                new CollectionService(new MaterialRewardStrategy()), onlineClient);

        AddressSearchOutcome outcome = onlineController.verifyAddress("Petaling Jaya");

        assertAll("successful lookup",
                () -> assertEquals(Status.FOUND, outcome.getStatus()),
                () -> assertEquals(1, outcome.getResults().size()));
    }

    @Test
    void verifyAddress_blankQuery_throwsValidationException() {
        assertThrows(ValidationException.class, () -> controller.verifyAddress("  "));
    }
}
