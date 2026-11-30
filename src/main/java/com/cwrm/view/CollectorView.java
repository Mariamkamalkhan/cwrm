package com.cwrm.view;

import com.cwrm.controller.ValidationException;
import com.cwrm.controller.WasteController;
import com.cwrm.model.PickupRequest;
import com.cwrm.model.WasteCollector;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.util.ArrayList;
import java.util.List;

/**
 * View: lets a waste collector see the pickups assigned to them and log a completed collection with its weight. The reward points are worked out by the service layer, not by this class. */
public class CollectorView extends JPanel {

    private static final long serialVersionUID = 1L;
    private static final String[] COLUMNS =
            {"ID", "Resident", "Waste type", "Address", "Date", "Status", "Collector"};

    private final transient WasteController controller;
    private final transient Runnable onDataChanged;
    private final JTextField weightField = new JTextField(ViewSupport.SHORT_FIELD_COLUMNS);
    private final JLabel statusLabel = new JLabel(" ");
    private final DefaultTableModel tableModel = ViewSupport.readOnlyModel(COLUMNS);
    private final JTable table = new JTable(tableModel);
    private final transient List<PickupRequest> shownRequests = new ArrayList<>();
    private transient WasteCollector collector;

    /** Creates the collector screen.
     * @param controller    the controller that handles every action
     * @param onDataChanged called after data changes so all screens refresh */
    public CollectorView(WasteController controller, Runnable onDataChanged) {
        super(new BorderLayout(ViewSupport.PAD, ViewSupport.PAD));
        this.controller = controller;
        this.onDataChanged = onDataChanged;
        add(ViewSupport.scrollable(table), BorderLayout.CENTER);
        add(buildBottomBar(), BorderLayout.SOUTH);
        ViewSupport.padded(this);
    }

    /** Sets the collector who is using the screen and refreshes it.
     * @param collector the signed-in collector */
    public void setCollector(WasteCollector collector) {
        this.collector = collector;
        refresh();
    }

    /** Reloads the table of assigned requests. */
    public void refresh() {
        tableModel.setRowCount(0);
        shownRequests.clear();
        if (collector == null) {
            return;
        }
        for (PickupRequest request : controller.getAssignedTo(collector)) {
            shownRequests.add(request);
            tableModel.addRow(ViewSupport.requestRow(request));
        }
    }

    private JPanel buildBottomBar() {
        JButton completeButton = new JButton("Log Completed Collection");
        completeButton.addActionListener(e -> completeSelected());
        JPanel controls = new JPanel(new FlowLayout(FlowLayout.LEFT));
        controls.add(new JLabel("Weight collected (kg)"));
        controls.add(weightField);
        controls.add(completeButton);
        JPanel bar = new JPanel(new BorderLayout());
        bar.add(controls, BorderLayout.NORTH);
        bar.add(statusLabel, BorderLayout.SOUTH);
        return bar;
    }

    private void completeSelected() {
        int row = table.getSelectedRow();
        PickupRequest selected = row < 0 ? null : shownRequests.get(row);
        try {
            int points = controller.completeCollection(selected, weightField.getText());
            ViewSupport.show(statusLabel, "Collection logged. " + points
                    + " reward points awarded.", ViewSupport.OK_COLOUR);
            weightField.setText("");
            onDataChanged.run();
        } catch (ValidationException e) {
            ViewSupport.show(statusLabel, e.getMessage(), ViewSupport.ERROR_COLOUR);
        }
    }
}
