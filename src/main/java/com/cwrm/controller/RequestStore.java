package com.cwrm.controller;

import com.cwrm.model.Administrator;
import com.cwrm.model.PickupRequest;
import com.cwrm.model.Resident;
import com.cwrm.model.User;
import com.cwrm.model.WasteCollector;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Simple in-memory storage for users, the pickup requests and the points each completed request earned.
 * The domain model has no persistence, so this class gives the GUI somewhere to keep data without changing any model or service class.
 * Replacing it with a database later would only affect this class. */
public class RequestStore {

    private static final String ID_FORMAT = "REQ%03d";

    private final List<User> users = new ArrayList<>();
    private final Map<String, PickupRequest> requests = new LinkedHashMap<>();
    private final Map<String, Integer> pointsByRequestId = new LinkedHashMap<>();
    private int requestCounter;

    /** Creates a store pre-loaded with demo residents, collectors and an administrator so the application can be used straight away. */
    public RequestStore() {
        users.add(new Resident("RES001", "Aisha Rahman", "aisha@example.com", "0123456781"));
        users.add(new Resident("RES002", "Daniel Lim", "daniel@example.com", "0123456782"));
        users.add(new WasteCollector("COL001", "Kumar Raj", "kumar@example.com", "0123456783"));
        users.add(new WasteCollector("COL002", "Siti Nur", "siti@example.com", "0123456784"));
        users.add(new Administrator("ADM001", "Lee Wei", "lee@example.com", "0123456785"));
    }

    /** @return all demo users in a fixed order */
    public List<User> getUsers() {
        return List.copyOf(users);
    }

    /** @return only the waste collectors */
    public List<WasteCollector> getCollectors() {
        List<WasteCollector> collectors = new ArrayList<>();
        for (User user : users) {
            if (user instanceof WasteCollector) {
                collectors.add((WasteCollector) user);
            }
        }
        return collectors;
    }

    /** Returns the ID the next stored request will use (example: REQ001).
     * The number is only used up when the request is added, so a booking that fails validation does not leave a gap in the IDs.
     * @return the next unused request ID */
    public String nextRequestId() {
        return String.format(ID_FORMAT, requestCounter + 1);
    }

    /** Stores a request and uses up its ID.
     * @param request the request to keep */
    public void add(PickupRequest request) {
        requests.put(request.getRequestId(), request);
        requestCounter++;
    }

    /** @return every request, oldest first */
    public List<PickupRequest> findAll() {
        return new ArrayList<>(requests.values());
    }

    /** Finds the requests booked by one resident.
     * @param resident the resident doing the booking
     * @return that resident's requests, sorted from oldest to newest */
    public List<PickupRequest> findByResident(Resident resident) {
        List<PickupRequest> found = new ArrayList<>();
        for (PickupRequest request : requests.values()) {
            if (request.getResident() == resident) {
                found.add(request);
            }
        }
        return found;
    }

    /** Finds the requests assigned to one collector.
     * @param collector the assigned collector
     * @return that collector's requests, oldest first */
    public List<PickupRequest> findByCollector(WasteCollector collector) {
        List<PickupRequest> found = new ArrayList<>();
        for (PickupRequest request : requests.values()) {
            if (request.getAssignedCollector() == collector) {
                found.add(request);
            }
        }
        return found;
    }

    /** Remembers how many points a completed request earned.
     * @param requestId the completed request
     * @param points    the points awarded */
    public void recordPoints(String requestId, int points) {
        pointsByRequestId.put(requestId, points);
    }

    /** @param requestId a request ID
     * @return the points that request earned, or 0 if none were recorded */
    public int pointsFor(String requestId) {
        return pointsByRequestId.getOrDefault(requestId, 0);
    }
}
