package com.cwrm.view;

import com.cwrm.api.AddressResult;
import com.cwrm.controller.AddressSearchOutcome;
import com.cwrm.controller.ValidationException;
import com.cwrm.controller.WasteController;
import com.cwrm.model.PickupRequest;
import com.cwrm.model.Resident;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingWorker;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** View: lets a resident book a pickup, verify the pickup address with the Nominatim API and see or cancel their own requests. All decisions are delegated to {@link WasteController}. */
public class BookingView extends JPanel {

    private static final long serialVersionUID = 1L;
    private static final int CELL_INSET = 2;
    private static final double FIELD_WEIGHT = 1.0;
    private static final String[] COLUMNS =
            {"ID", "Resident", "Waste type", "Address", "Date", "Status", "Collector"};

    private final transient WasteController controller;
    private final transient Runnable onDataChanged;
    private final JComboBox<String> wasteTypeBox =
            new JComboBox<>(WasteController.WASTE_TYPES.toArray(new String[0]));
    private final JTextField descriptionField = new JTextField(ViewSupport.TEXT_FIELD_COLUMNS);
    private final JTextField addressField = new JTextField(ViewSupport.TEXT_FIELD_COLUMNS);
    private final JTextField dateField = new JTextField(ViewSupport.SHORT_FIELD_COLUMNS);
    private final JComboBox<AddressResult> matchBox = new JComboBox<>();
    private final JButton verifyButton = new JButton("Verify Address");
    private final JButton useMatchButton = new JButton("Use Selected Address");
    private final JLabel statusLabel = new JLabel(" ");
    private final DefaultTableModel tableModel = ViewSupport.readOnlyModel(COLUMNS);
    private final JTable table = new JTable(tableModel);
    private final transient List<PickupRequest> shownRequests = new ArrayList<>();
    private transient Resident resident;

    /** Creates the booking screen.
     * @param controller    the controller that handles every action
     * @param onDataChanged called after data changes so all screens refresh */
    public BookingView(WasteController controller, Runnable onDataChanged) {
        super(new BorderLayout(ViewSupport.PAD, ViewSupport.PAD));
        this.controller = controller;
        this.onDataChanged = onDataChanged;
        dateField.setText(LocalDate.now().plusDays(1).toString());
        add(buildForm(), BorderLayout.NORTH);
        add(ViewSupport.scrollable(table), BorderLayout.CENTER);
        add(buildBottomBar(), BorderLayout.SOUTH);
        ViewSupport.padded(this);
        wireActions();
    }

    /** Sets the resident who is using the screen and refreshes it.
     * @param resident the signed-in resident */
    public void setResident(Resident resident) {
        this.resident = resident;
        refresh();
    }

    /** Reloads the request table from the controller. */
    public void refresh() {
        tableModel.setRowCount(0);
        shownRequests.clear();
        if (resident == null) {
            return;
        }
        for (PickupRequest request : controller.getRequestsFor(resident)) {
            shownRequests.add(request);
            tableModel.addRow(ViewSupport.requestRow(request));
        }
    }

    private JPanel buildForm() {
        JPanel form = new JPanel(new GridBagLayout());
        addRow(form, 0, "Waste type", wasteTypeBox, null);
        addRow(form, 1, "Description (optional)", descriptionField, null);
        addRow(form, 2, "Pickup address", addressField, verifyButton);
        addRow(form, 3, "Address matches", matchBox, useMatchButton);
        addRow(form, 4, "Preferred date (yyyy-MM-dd)", dateField, null);
        matchBox.setEnabled(false);
        useMatchButton.setEnabled(false);
        return form;
    }

    private void addRow(JPanel form, int row, String label,
                        java.awt.Component field, java.awt.Component extra) {
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(CELL_INSET, CELL_INSET, CELL_INSET, CELL_INSET);
        c.gridy = row;
        c.anchor = GridBagConstraints.WEST;
        form.add(new JLabel(label), c);
        c.fill = GridBagConstraints.HORIZONTAL;
        c.weightx = FIELD_WEIGHT;
        form.add(field, c);
        c.weightx = 0;
        if (extra != null) {
            form.add(extra, c);
        }
    }

    private JPanel buildBottomBar() {
        JButton submitButton = new JButton("Submit Request");
        JButton cancelButton = new JButton("Cancel Selected Request");
        submitButton.addActionListener(e -> submit());
        cancelButton.addActionListener(e -> cancelSelected());
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT));
        buttons.add(submitButton);
        buttons.add(cancelButton);
        JPanel bar = new JPanel(new BorderLayout());
        bar.add(buttons, BorderLayout.NORTH);
        bar.add(statusLabel, BorderLayout.SOUTH);
        return bar;
    }

    private void wireActions() {
        verifyButton.addActionListener(e -> verifyAddress());
        useMatchButton.addActionListener(e -> useSelectedMatch());
    }

    private void submit() {
        try {
            PickupRequest request = controller.submitBooking(resident,
                    (String) wasteTypeBox.getSelectedItem(), descriptionField.getText(),
                    addressField.getText(), dateField.getText());
            ViewSupport.show(statusLabel, "Request " + request.getRequestId()
                    + " submitted.", ViewSupport.OK_COLOUR);
            onDataChanged.run();
        } catch (ValidationException e) {
            ViewSupport.show(statusLabel, e.getMessage(), ViewSupport.ERROR_COLOUR);
        }
    }

    private void cancelSelected() {
        int row = table.getSelectedRow();
        PickupRequest selected = row < 0 ? null : shownRequests.get(row);
        try {
            controller.cancelRequest(selected);
            ViewSupport.show(statusLabel, "Request cancelled.", ViewSupport.OK_COLOUR);
            onDataChanged.run();
        } catch (ValidationException e) {
            ViewSupport.show(statusLabel, e.getMessage(), ViewSupport.ERROR_COLOUR);
        }
    }

    private void verifyAddress() {
        verifyButton.setEnabled(false);
        ViewSupport.show(statusLabel, "Searching...", ViewSupport.OK_COLOUR);
        String query = addressField.getText();
        new SwingWorker<AddressSearchOutcome, Void>() {
            @Override
            protected AddressSearchOutcome doInBackground() throws ValidationException {
                return controller.verifyAddress(query);
            }

            @Override
            protected void done() {
                verifyButton.setEnabled(true);
                showSearchResult(this);
            }
        }.execute();
    }

    private void showSearchResult(SwingWorker<AddressSearchOutcome, Void> worker) {
        try {
            applyOutcome(worker.get());
        } catch (java.util.concurrent.ExecutionException e) {
            String message = e.getCause() instanceof ValidationException
                    ? e.getCause().getMessage() : "The address search failed.";
            ViewSupport.show(statusLabel, message, ViewSupport.ERROR_COLOUR);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private void applyOutcome(AddressSearchOutcome outcome) {
        matchBox.removeAllItems();
        for (AddressResult result : outcome.getResults()) {
            matchBox.addItem(result);
        }
        boolean hasMatches = !outcome.getResults().isEmpty();
        matchBox.setEnabled(hasMatches);
        useMatchButton.setEnabled(hasMatches);
        boolean problem = outcome.getStatus() == AddressSearchOutcome.Status.ERROR;
        boolean stale = outcome.getStatus() == AddressSearchOutcome.Status.LAST_KNOWN;
        ViewSupport.show(statusLabel, outcome.getMessage(), problem ? ViewSupport.ERROR_COLOUR
                : stale ? ViewSupport.WARN_COLOUR : ViewSupport.OK_COLOUR);
    }

    private void useSelectedMatch() {
        AddressResult chosen = (AddressResult) matchBox.getSelectedItem();
        if (chosen != null) {
            addressField.setText(chosen.getDisplayName());
        }
    }
}
