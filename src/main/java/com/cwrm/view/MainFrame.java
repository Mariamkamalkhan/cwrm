package com.cwrm.view;

import com.cwrm.controller.WasteController;
import com.cwrm.model.Administrator;
import com.cwrm.model.Resident;
import com.cwrm.model.User;
import com.cwrm.model.WasteCollector;

import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTabbedPane;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;

/** The application window. A user selector at the top chooses who is using the system, and the tabs below show only the screens that role may use: residents see Booking and Rewards, collectors see their pickups, administrators see the management screen. */
public class MainFrame extends JFrame {

    private static final long serialVersionUID = 1L;
    private static final int WINDOW_WIDTH = 900;
    private static final int WINDOW_HEIGHT = 560;

    private final transient WasteController controller;
    private final JComboBox<User> userBox = new JComboBox<>();
    private final JTabbedPane tabs = new JTabbedPane();
    private final BookingView bookingView;
    private final RewardsView rewardsView;
    private final CollectorView collectorView;
    private final AdminView adminView;

    /** Builds the window and shows the first demo user's screens.
     * @param controller the controller shared by every screen */
    public MainFrame(WasteController controller) {
        super("Community Waste and Recycling Manager");
        this.controller = controller;
        bookingView = new BookingView(controller, this::refreshAll);
        rewardsView = new RewardsView(controller);
        collectorView = new CollectorView(controller, this::refreshAll);
        adminView = new AdminView(controller, this::refreshAll);
        setLayout(new BorderLayout());
        add(buildUserBar(), BorderLayout.NORTH);
        add(tabs, BorderLayout.CENTER);
        setSize(new Dimension(WINDOW_WIDTH, WINDOW_HEIGHT));
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setLocationRelativeTo(null);
        showScreensForSelectedUser();
    }

    private JPanel buildUserBar() {
        for (User user : controller.getUsers()) {
            userBox.addItem(user);
        }
        userBox.setRenderer(ViewSupport.userRenderer());
        userBox.addActionListener(e -> showScreensForSelectedUser());
        JPanel bar = new JPanel(new FlowLayout(FlowLayout.LEFT));
        bar.add(new JLabel("Signed in as:"));
        bar.add(userBox);
        return bar;
    }

    private void showScreensForSelectedUser() {
        User user = (User) userBox.getSelectedItem();
        tabs.removeAll();
        if (user instanceof Resident) {
            bookingView.setResident((Resident) user);
            rewardsView.setResident((Resident) user);
            tabs.addTab("Book a Pickup", bookingView);
            tabs.addTab("My Rewards", rewardsView);
        } else if (user instanceof WasteCollector) {
            collectorView.setCollector((WasteCollector) user);
            tabs.addTab("My Collections", collectorView);
        } else if (user instanceof Administrator) {
            adminView.refresh();
            tabs.addTab("Administration", adminView);
        }
    }

    private void refreshAll() {
        bookingView.refresh();
        rewardsView.refresh();
        collectorView.refresh();
        adminView.refresh();
    }
}
