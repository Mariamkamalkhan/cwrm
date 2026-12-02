package com.cwrm.view;

import com.cwrm.controller.ValidationException;
import com.cwrm.controller.WasteController;
import com.cwrm.model.PickupRequest;
import com.cwrm.model.WasteCollector;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.util.ArrayList;
import java.util.List;

/** View: lets an administrator assign collectors to pending requests, cancel requests and switch the reward rule between the standard material rates and a recycling campaign. */
public class AdminView extends JPanel {

    private static final long serialVersionUID = 1L;
    private static final String DEFAULT_BONUS = "10";
    private static final String[] COLUMNS =
            {"ID", "Resident", "Waste type", "Address", "Date", "Status", "Collector"};

    private final transient WasteController controller;
    private final transient Runnable onDataChanged;
    private final JComboBox<WasteCollector> collectorBox = new JComboBox<>();
    private final JTextField bonusField = new JTextField(DEFAULT_BONUS, ViewSupport.SHORT_FIELD_COLUMNS);
    private final JLabel ruleLabel = new JLabel(" ");
    private final JLabel statusLabel = new JLabel(" ");
    private final DefaultTableModel tableModel = ViewSupport.readOnlyModel(COLUMNS);
    private final JTable table = new JTable(tableModel);
    private final transient List<PickupRequest> shownRequests = new ArrayList<>();

    /** Creates the administrator screen.
     * @param controller    the controller that handles every action
     * @param onDataChanged called after data changes so all screens refresh */
    public AdminView(WasteController controller, Runnable onDataChanged) {
        super(new BorderLayout(ViewSupport.PAD, ViewSupport.PAD));
        this.controller = controller;
        this.onDataChanged = onDataChanged;
        collectorBox.setRenderer(ViewSupport.userRenderer());
        for (WasteCollector collector : controller.getCollectors()) {
            collectorBox.addItem(collector);
        }
        add(buildCampaignPanel(), BorderLayout.NORTH);
        add(ViewSupport.scrollable(table), BorderLayout.CENTER);
        add(buildBottomBar(), BorderLayout.SOUTH);
        ViewSupport.padded(this);
    }

    /** Reloads the request table and the active rule label. */
    public void refresh() {
        tableModel.setRowCount(0);
        shownRequests.clear();
        ruleLabel.setText("Active reward rule: " + controller.getActiveRuleName());
        for (PickupRequest request : controller.getAllRequests()) {
            shownRequests.add(request);
            tableModel.addRow(ViewSupport.requestRow(request));
        }
    }

    private JPanel buildCampaignPanel() {
        JButton campaignButton = new JButton("Start Campaign");
        JButton standardButton = new JButton("Use Standard Rates");
        campaignButton.addActionListener(e -> startCampaign());
        standardButton.addActionListener(e -> useStandardRates());
        JPanel panel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        panel.add(new JLabel("Bonus points per kg"));
        panel.add(bonusField);
        panel.add(campaignButton);
        panel.add(standardButton);
        panel.add(ruleLabel);
        return panel;
    }

    private JPanel buildBottomBar() {
        JButton assignButton = new JButton("Assign Collector");
        JButton cancelButton = new JButton("Cancel Request");
        assignButton.addActionListener(e -> assignSelected());
        cancelButton.addActionListener(e -> cancelSelected());
        JPanel controls = new JPanel(new FlowLayout(FlowLayout.LEFT));
        controls.add(new JLabel("Collector"));
        controls.add(collectorBox);
        controls.add(assignButton);
        controls.add(cancelButton);
        JPanel bar = new JPanel(new BorderLayout());
        bar.add(controls, BorderLayout.NORTH);
        bar.add(statusLabel, BorderLayout.SOUTH);
        return bar;
    }

    private PickupRequest selectedRequest() {
        int row = table.getSelectedRow();
        return row < 0 ? null : shownRequests.get(row);
    }

    private void assignSelected() {
        try {
            controller.assignCollector(selectedRequest(),
                    (WasteCollector) collectorBox.getSelectedItem());
            finish("Collector assigned.");
        } catch (ValidationException e) {
            ViewSupport.show(statusLabel, e.getMessage(), ViewSupport.ERROR_COLOUR);
        }
    }

    private void cancelSelected() {
        try {
            controller.cancelRequest(selectedRequest());
            finish("Request cancelled.");
        } catch (ValidationException e) {
            ViewSupport.show(statusLabel, e.getMessage(), ViewSupport.ERROR_COLOUR);
        }
    }

    private void startCampaign() {
        try {
            controller.activateCampaign(bonusField.getText());
            finish("Campaign started.");
        } catch (ValidationException e) {
            ViewSupport.show(statusLabel, e.getMessage(), ViewSupport.ERROR_COLOUR);
        }
    }

    private void useStandardRates() {
        controller.useStandardRules();
        finish("Standard rates restored.");
    }

    private void finish(String message) {
        ViewSupport.show(statusLabel, message, ViewSupport.OK_COLOUR);
        onDataChanged.run();
    }
}
