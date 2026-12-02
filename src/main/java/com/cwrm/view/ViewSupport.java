package com.cwrm.view;

import com.cwrm.model.PickupRequest;
import com.cwrm.model.User;

import javax.swing.BorderFactory;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.table.DefaultTableModel;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;

/** Small helpers shared by the CWRM views, so each view only contains its own screen layout. Contains no business logic. */
final class ViewSupport {

    static final int PAD = 8;
    static final int TEXT_FIELD_COLUMNS = 24;
    static final int SHORT_FIELD_COLUMNS = 10;
    static final Color OK_COLOUR = Color.GREEN.darker();
    static final Color WARN_COLOUR = Color.ORANGE;
    static final Color ERROR_COLOUR = Color.RED;

    private static final int TABLE_HEIGHT = 180;
    private static final int TABLE_WIDTH = 720;
    private static final String NO_COLLECTOR = "-";

    private ViewSupport() {
        // Utility class - no instances
    }

    /** Creates a table model whose cells cannot be edited by the user.
     * @param columns the column headings
     * @return an empty read-only model */
    static DefaultTableModel readOnlyModel(String... columns) {
        return new DefaultTableModel(columns, 0) {
            private static final long serialVersionUID = 1L;

            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
    }

    /** Wraps a model in a single-selection table inside a scroll pane.
     * @param table the table to wrap
     * @return the scroll pane holding the table */
    static JScrollPane scrollable(JTable table) {
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        JScrollPane pane = new JScrollPane(table);
        pane.setPreferredSize(new Dimension(TABLE_WIDTH, TABLE_HEIGHT));
        return pane;
    }

    /** Adds an empty border so a component does not touch the window edge.
     * @param component the component to pad
     * @return the same component, for chaining */
    static <T extends JComponent> T padded(T component) {
        component.setBorder(BorderFactory.createEmptyBorder(PAD, PAD, PAD, PAD));
        return component;
    }

    /** Shows a message in a status label using the given color.
     * @param label  the label to update
     * @param text   the message
     * @param colour the text colour */
    static void show(JLabel label, String text, Color colour) {
        label.setForeground(colour);
        label.setText(text);
    }

    /** Turns a request into one table row.
     * @param request the request to show
     * @return the cell values, in the order used by every request table */
    static Object[] requestRow(PickupRequest request) {
        String collector = request.getAssignedCollector() == null
                ? NO_COLLECTOR : request.getAssignedCollector().getFullName();
        return new Object[] {request.getRequestId(), request.getResident().getFullName(),
                request.getWasteType(), request.getPickupAddress(),
                request.getPreferredDate(), request.getStatus(), collector};
    }

    /** Describes a user for lists, for example "Aisha Rahman (Resident)".
     * @param user the user to describe
     * @return the display text */
    static String describe(User user) {
        return user.getFullName() + " (" + user.getClass().getSimpleName() + ")";
    }

    /** Creates a combo-box renderer that shows users by name and role instead of their default object text.
     * @return a renderer for lists of {@link User} */
    static DefaultListCellRenderer userRenderer() {
        return new DefaultListCellRenderer() {
            private static final long serialVersionUID = 1L;

            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value,
                    int index, boolean selected, boolean focused) {
                super.getListCellRendererComponent(list, value, index, selected, focused);
                setText(value instanceof User ? describe((User) value) : "");
                return this;
            }
        };
    }
}
