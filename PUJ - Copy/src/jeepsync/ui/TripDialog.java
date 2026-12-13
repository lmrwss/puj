package jeepsync.ui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.Font;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;

import jeepsync.exception.DataStorageException;
import jeepsync.exception.InvalidInputException;
import jeepsync.model.PassengerType;
import jeepsync.model.TripRecord;
import jeepsync.service.JeepSyncSystem;
import jeepsync.service.RouteData;
import jeepsync.util.Format;

/** A small window for changing a recorded trip. */
public class TripDialog extends JDialog {

    private static final long serialVersionUID = 1L;

    private final TripRecord trip;

    private final JComboBox<String> origin =
            Theme.combo("Select Current Location", RouteData.getStops());
    private final JComboBox<String> destination =
            Theme.combo("Select Destination", RouteData.getStops());
    private final JComboBox<String> passengerType =
            Theme.combo("Select Passenger Type", PassengerType.labels());
    private final JLabel fareLabel = Theme.label(" ", Font.BOLD, 16, Theme.BLUE);
    private final JLabel message = Theme.messageLabel();

    private boolean saved;

    /** The window to edit a trip. */
    private TripDialog(Component parent, TripRecord trip) {

        super(SwingUtilities.getWindowAncestor(parent), "Edit Trip", ModalityType.APPLICATION_MODAL);

        this.trip = trip;

        // fill in the trip's current values
        origin.setSelectedItem(trip.getOrigin());
        Theme.setOptions(destination, "Select Destination", RouteData.getStops(), trip.getOrigin());
        destination.setSelectedItem(trip.getDestination());
        passengerType.setSelectedItem(trip.getPassengerType().getLabel());

        origin.addActionListener(e -> {
            Theme.setOptions(destination, "Select Destination",
                    RouteData.getStops(), Theme.valueOf(origin));
            updateFare();
        });
        destination.addActionListener(e -> updateFare());
        passengerType.addActionListener(e -> updateFare());

        JButton save = Theme.primaryButton("Save Changes");
        JButton cancel = Theme.secondaryButton("Cancel");

        save.addActionListener(e -> save());
        cancel.addActionListener(e -> dispose());

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        buttons.setOpaque(false);
        buttons.add(cancel);
        buttons.add(save);

        StackPanel form = new StackPanel();
        form.addRow(Theme.sectionTitle("Edit Trip"));
        form.addRow(Theme.field("Current Location", origin), 16);
        form.addRow(Theme.field("Destination", destination), 12);
        form.addRow(Theme.field("Passenger Type", passengerType), 12);
        form.addRow(fareLabel, 14);
        form.addRow(message, 6);
        form.addRow(buttons, 12);

        JPanel content = new JPanel(new BorderLayout());
        content.setBackground(Color.WHITE);
        content.setBorder(new EmptyBorder(24, 28, 22, 28));
        content.add(form);

        setContentPane(content);
        getRootPane().setDefaultButton(save);
        setSize(440, 470);
        setLocationRelativeTo(getOwner());

        updateFare();
    }

    /** Opens the window; true when the trip was changed and saved. */
    public static boolean edit(Component parent, TripRecord trip) {

        TripDialog dialog = new TripDialog(parent, trip);
        dialog.setVisible(true);   // waits here until the window closes

        return dialog.saved;
    }

    /** Shows the fare for the chosen stops and type. */
    private void updateFare() {

        try {
            String from = BasePanel.requireChoice(origin, "Choose the current location.");
            String to = BasePanel.requireChoice(destination, "Choose the destination.");
            PassengerType type = PassengerType.fromLabel(
                    BasePanel.requireChoice(passengerType, "Choose the passenger type."));

            fareLabel.setText("New fare: " + Format.peso(RouteData.calculateFare(from, to, type)));

        } catch (InvalidInputException e) {

            fareLabel.setText(e.getMessage());
        }
    }

    /** Saves the edited trip. */
    private void save() {

        Theme.clear(message);

        try {
            String from = BasePanel.requireChoice(origin, "Please complete all fields.");
            String to = BasePanel.requireChoice(destination, "Please complete all fields.");
            PassengerType type = PassengerType.fromLabel(
                    BasePanel.requireChoice(passengerType, "Please complete all fields."));

            JeepSyncSystem.getTripManager().updateTrip(trip.getId(), from, to, type);

            saved = true;
            dispose();

        } catch (InvalidInputException e) {

            Theme.error(message, e.getMessage());

        } catch (DataStorageException e) {

            Theme.error(message, "Could not save. " + e.getMessage());
        }
    }
}
