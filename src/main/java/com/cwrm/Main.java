package com.cwrm;
import com.cwrm.controller.WasteController;
import com.cwrm.view.MainFrame;

import javax.swing.SwingUtilities;
/**
 * Application entry point for the Community Waste and Recycling
 * Manager (CWRM). Launches the Swing GUI on the Event Dispatch Thread.
 */
public final class Main {
    private Main() {
        // Utility class - no instances
    }
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() ->
                new MainFrame(new WasteController()).setVisible(true));
    }
}
