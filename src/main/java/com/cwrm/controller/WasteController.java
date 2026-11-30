package com.cwrm.controller;

import com.cwrm.api.AddressLookupClient;
import com.cwrm.api.AddressLookupException;
import com.cwrm.api.AddressResult;
import com.cwrm.controller.AddressSearchOutcome.Status;
import com.cwrm.model.CollectionStatus;
import com.cwrm.model.PickupRequest;
import com.cwrm.model.PickupRequestBuilder;
import com.cwrm.model.Resident;
import com.cwrm.model.User;
import com.cwrm.model.WasteCollector;
import com.cwrm.service.CollectionService;
import com.cwrm.strategy.CampaignRewardStrategy;
import com.cwrm.strategy.MaterialRewardStrategy;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Collections;
import java.util.List;

/** MVC structure's controller. All raw text is passed to this. The input is validated, then the model, service layer, and API address are called. Afterwards, either results or a {@link ValidationException} is called. */

public class WasteController {

    /** The waste types offered by the booking form. */
    public static final List<String> WASTE_TYPES = List.of(
            "Paper", "Plastic", "Aluminium", "Glass", "Bulky waste");

    private static final String STANDARD_RULE = "Standard material rates";

    private final RequestStore store;
    private final CollectionService service;
    private final AddressLookupClient addressClient;
    private String activeRuleName = STANDARD_RULE;

    /** Creates a controller attached to the Nominatim client and the standard material reward rule. */
    public WasteController() {
        this(new RequestStore(), new CollectionService(new MaterialRewardStrategy()),
                new AddressLookupClient());
    }

    /** Creates a controller with injected collaborators (used by tests).
     * @param store         Stores requests
     * @param service       Completes collections and awards points
     * @param addressClient Looks up addresses */
    public WasteController(RequestStore store, CollectionService service,
                           AddressLookupClient addressClient) {
        this.store = store;
        this.service = service;
        this.addressClient = addressClient;
    }

    /**
     * @return all demo users */
    public List<User> getUsers() {
        return store.getUsers();
    }

    /**
     * @return all waste collectors */
    public List<WasteCollector> getCollectors() {
        return store.getCollectors();
    }

    /**
     * @return every request */
    public List<PickupRequest> getAllRequests() {
        return store.findAll();
    }

    /**
     * @param resident A resident (user that sends collection requests)
     * @return that resident's requests */
    public List<PickupRequest> getRequestsFor(Resident resident) {
        return store.findByResident(resident);
    }

    /**
     * @param collector A collector (user that collection requests are assigned to and that completes said requests)
     * @return the requests assigned to that collector */
    public List<PickupRequest> getAssignedTo(WasteCollector collector) {
        return store.findByCollector(collector);
    }

    /**
     * @param request A request (Sent by residents, assigned to a collector or cancelled by administrators, and completed by collectors)
     * @return the points that request earned, 0 if not completed */
    public int getPointsEarned(PickupRequest request) {
        return store.pointsFor(request.getRequestId());
    }

    /** @return the name of the reward rule currently in use */
    public String getActiveRuleName() {
        return activeRuleName;
    }

    /** Validates the booking form and creates a pickup request with the Builder. The description is optional; all other fields are required.
     * @param resident    the resident that is booking the pickup
     * @param wasteType   one of {@link #WASTE_TYPES}
     * @param description optional extra detail (may be blank)
     * @param address     the pickup address
     * @param dateText    the preferred date as yyyy-mm-dd
     * @return the new currently pending request
     * @throws ValidationException if any field is invalid */
    public PickupRequest submitBooking(Resident resident, String wasteType,
                                       String description, String address,
                                       String dateText) throws ValidationException {
        requireWasteType(wasteType);
        LocalDate date = parseDate(dateText);
        try {
            PickupRequest request = new PickupRequestBuilder()
                    .setRequestId(store.nextRequestId())
                    .setResident(resident)
                    .setWasteType(wasteType)
                    .setDescription(description)
                    .setPickupAddress(address)
                    .setPreferredDate(date)
                    .build();
            store.add(request);
            return request;
        } catch (IllegalArgumentException e) {
            throw new ValidationException(e.getMessage());
        }
    }

    /** Assigns a collector to a pending request.
     * @param request   the request to assign
     * @param collector the collector to assign
     * @throws ValidationException if nothing is selected or the request is no longer pending */
    public void assignCollector(PickupRequest request, WasteCollector collector)
            throws ValidationException {
        if (request == null || collector == null) {
            throw new ValidationException("Select a request and a collector first.");
        }
        if (request.getStatus() != CollectionStatus.PENDING) {
            throw new ValidationException("Only pending requests can be assigned.");
        }
        request.assignCollector(collector);
    }

    /** Cancels a request that is not yet completed.
     * @param request the request to cancel
     * @throws ValidationException if nothing is selected or the request is already completed */
    public void cancelRequest(PickupRequest request) throws ValidationException {
        if (request == null) {
            throw new ValidationException("Select a request first.");
        }
        try {
            request.cancelRequest();
        } catch (IllegalStateException e) {
            throw new ValidationException(e.getMessage());
        }
    }

    /** Logs a completed collection and credits the resident's points.
     * @param request    the assigned request that was collected
     * @param weightText the collected weight in kilograms, as typed
     * @return the points awarded
     * @throws ValidationException if nothing is selected, the weight is not a positive number, or the request is not assigned */
    public int completeCollection(PickupRequest request, String weightText)
            throws ValidationException {
        if (request == null) {
            throw new ValidationException("Select a request first.");
        }
        double weight = parseNumber(weightText,
                "Enter the weight as a number in kg, for example 2.5.");
        try {
            int points = service.completeCollection(request, weight);
            store.recordPoints(request.getRequestId(), points);
            return points;
        } catch (IllegalArgumentException | IllegalStateException e) {
            throw new ValidationException(e.getMessage());
        }
    }

    /** Switches the reward rule to a campaign paying a flat bonus per kg.
     * @param bonusText bonus points per kg, as typed
     * @throws ValidationException if the bonus is not a whole number that is zero or more */
    public void activateCampaign(String bonusText) throws ValidationException {
        try {
            int bonus = Integer.parseInt(bonusText == null ? "" : bonusText.trim());
            service.setRewardStrategy(new CampaignRewardStrategy(bonus));
            activeRuleName = "Campaign: " + bonus + " points per kg";
        } catch (NumberFormatException e) {
            throw new ValidationException(
                    "Enter the bonus as a whole number of points per kg.");
        } catch (IllegalArgumentException e) {
            throw new ValidationException(e.getMessage());
        }
    }

    /** Switches the reward rule back to the standard material rates. */
    public void useStandardRules() {
        service.setRewardStrategy(new MaterialRewardStrategy());
        activeRuleName = STANDARD_RULE;
    }

    /** Looks up an address and turns every outcome, success or failure, into a message the booking screen can display.
     * @param query the address text typed by the user
     * @return the matches and the message to show
     * @throws ValidationException if the query is blank */
    public AddressSearchOutcome verifyAddress(String query) throws ValidationException {
        if (query == null || query.isBlank()) {
            throw new ValidationException("Enter an address to verify.");
        }
        try {
            List<AddressResult> results = addressClient.search(query);
            return describe(results, addressClient.isLastResultFromCache());
        } catch (AddressLookupException e) {
            return new AddressSearchOutcome(Status.ERROR,
                    Collections.emptyList(), e.getMessage());
        }
    }

    private AddressSearchOutcome describe(List<AddressResult> results, boolean cached) {
        if (cached) {
            return new AddressSearchOutcome(Status.LAST_KNOWN, results,
                    "The address service is unavailable. Showing last known results.");
        }
        if (results.isEmpty()) {
            return new AddressSearchOutcome(Status.NO_MATCH, results,
                    "No matching address found. You can still type it manually.");
        }
        return new AddressSearchOutcome(Status.FOUND, results,
                results.size() + " match(es) found. Select one to use it.");
    }

    private void requireWasteType(String wasteType) throws ValidationException {
        if (wasteType == null || !WASTE_TYPES.contains(wasteType)) {
            throw new ValidationException("Choose a waste type from the list.");
        }
    }

    private LocalDate parseDate(String dateText) throws ValidationException {
        try {
            return LocalDate.parse(dateText == null ? "" : dateText.trim());
        } catch (DateTimeParseException e) {
            throw new ValidationException(
                    "Enter the date as yyyy-MM-dd, for example 2026-12-05.");
        }
    }

    private double parseNumber(String text, String errorMessage)
            throws ValidationException {
        try {
            return Double.parseDouble(text == null ? "" : text.trim());
        } catch (NumberFormatException e) {
            throw new ValidationException(errorMessage);
        }
    }
}
