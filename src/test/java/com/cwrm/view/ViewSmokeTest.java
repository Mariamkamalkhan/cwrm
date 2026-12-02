package com.cwrm.view;

import com.cwrm.controller.ValidationException;
import com.cwrm.controller.WasteController;
import com.cwrm.model.PickupRequest;
import com.cwrm.model.Resident;
import com.cwrm.model.WasteCollector;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import javax.swing.JTable;
import java.awt.Component;
import java.awt.Container;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

/** Checks that the screens build and show controller data. Only panels are created (no JFrame), so these tests also run on a headless CI server. */
class ViewSmokeTest {

    private WasteController controller;
    private Resident aisha;
    private Resident daniel;

    @BeforeEach
    void setUp() {
        controller = new WasteController();
        aisha = (Resident) controller.getUsers().get(0);
        daniel = (Resident) controller.getUsers().get(1);
    }

    private static JTable findTable(Container container) {
        for (Component child : container.getComponents()) {
            if (child instanceof JTable) {
                return (JTable) child;
            }
            if (child instanceof Container) {
                JTable nested = findTable((Container) child);
                if (nested != null) {
                    return nested;
                }
            }
        }
        return null;
    }

    private void book(Resident who) throws ValidationException {
        controller.submitBooking(who, "Paper", "", "1 Jalan SS 2/72",
                LocalDate.now().plusDays(1).toString());
    }

    @Test
    void bookingView_twoResidentsBooked_showsOnlyTheSignedInResidentsRequests() throws ValidationException {
        book(aisha);
        book(daniel);
        BookingView view = new BookingView(controller, () -> { });

        view.setResident(aisha);

        assertEquals(1, findTable(view).getRowCount());
    }

    @Test
    void adminView_refresh_showsEveryRequest() throws ValidationException {
        book(aisha);
        book(daniel);
        AdminView view = new AdminView(controller, () -> { });

        view.refresh();

        assertEquals(2, findTable(view).getRowCount());
    }

    @Test
    void collectorView_unassignedRequest_isNotListed() throws ValidationException {
        book(aisha);
        WasteCollector collector = controller.getCollectors().get(0);
        CollectorView view = new CollectorView(controller, () -> { });

        view.setCollector(collector);

        assertEquals(0, findTable(view).getRowCount());
    }

    @Test
    void rewardsView_completedCollection_listsEarnedPoints() throws ValidationException {
        book(aisha);
        PickupRequest request = controller.getRequestsFor(aisha).get(0);
        controller.assignCollector(request, controller.getCollectors().get(0));
        controller.completeCollection(request, "2");
        RewardsView view = new RewardsView(controller);

        view.setResident(aisha);

        assertEquals(1, findTable(view).getRowCount());
    }
}
