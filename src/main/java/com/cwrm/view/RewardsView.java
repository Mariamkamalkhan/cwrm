package com.cwrm.view;

import com.cwrm.controller.WasteController;
import com.cwrm.model.CollectionStatus;
import com.cwrm.model.PickupRequest;
import com.cwrm.model.Resident;

import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;

/** View: shows a resident's reward points balance, the reward rule in use and the completed collections that earned points. Read-only: it only displays what the controller and model provide. */
public class RewardsView extends JPanel {

    private static final long serialVersionUID = 1L;
    private static final String[] COLUMNS = {"Request", "Waste type", "Date", "Points earned"};

    private final transient WasteController controller;
    private final JLabel balanceLabel = new JLabel(" ");
    private final JLabel ruleLabel = new JLabel(" ");
    private final DefaultTableModel tableModel = ViewSupport.readOnlyModel(COLUMNS);
    private transient Resident resident;

    /** Creates the rewards screen.
     * @param controller the controller that supplies the data */
    public RewardsView(WasteController controller) {
        super(new BorderLayout(ViewSupport.PAD, ViewSupport.PAD));
        this.controller = controller;
        JPanel header = new JPanel(new BorderLayout());
        header.add(balanceLabel, BorderLayout.NORTH);
        header.add(ruleLabel, BorderLayout.SOUTH);
        add(header, BorderLayout.NORTH);
        add(ViewSupport.scrollable(new JTable(tableModel)), BorderLayout.CENTER);
        ViewSupport.padded(this);
    }

    /** Sets the resident who is using the screen and refreshes it.
     * @param resident the signed-in resident */
    public void setResident(Resident resident) {
        this.resident = resident;
        refresh();
    }

    /** Reloads the balance and the earned-points table. */
    public void refresh() {
        tableModel.setRowCount(0);
        ruleLabel.setText("Active reward rule: " + controller.getActiveRuleName());
        if (resident == null) {
            balanceLabel.setText(" ");
            return;
        }
        balanceLabel.setText("Reward points balance: " + resident.getRewardPoints());
        for (PickupRequest request : controller.getRequestsFor(resident)) {
            if (request.getStatus() == CollectionStatus.COMPLETED) {
                tableModel.addRow(new Object[] {request.getRequestId(), request.getWasteType(),
                        request.getPreferredDate(), controller.getPointsEarned(request)});
            }
        }
    }
}
