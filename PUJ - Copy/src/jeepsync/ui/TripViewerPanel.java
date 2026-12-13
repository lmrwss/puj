package jeepsync.ui;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.util.ArrayList;
import java.util.List;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;

import jeepsync.exception.DataStorageException;
import jeepsync.exception.InvalidInputException;
import jeepsync.model.PassengerType;
import jeepsync.model.TripRecord;
import jeepsync.model.User;
import jeepsync.service.JeepSyncSystem;
import jeepsync.service.RouteData;
import jeepsync.service.TripManager;
import jeepsync.util.Format;

/** Trip Viewer: record passenger trips, then search, sort, edit and delete them. */
public class TripViewerPanel extends BasePanel {

    private static final long serialVersionUID = 1L;

    private static final String ALL_TYPES = "All passenger types";

    // ---------- summary ----------
    private final JLabel totalPassengers = Theme.statValue("0");
    private final JLabel totalCollection = Theme.statValue(Format.peso(0));

    // ---------- record a trip ----------
    private final JComboBox<String> origin =
            Theme.combo("Select Current Location", RouteData.getStops());
    private final JComboBox<String> destination =
            Theme.combo("Select Destination", RouteData.getStops());
    private final JComboBox<String> passengerType =
            Theme.combo("Select Passenger Type", PassengerType.labels());
    private final JLabel fareAmount = Theme.label(Format.peso(0), Font.BOLD, 30, Theme.BLUE);
    private final JLabel fareDetail = Theme.muted("Select a location, destination and passenger type.");
    private final JLabel recordMessage = Theme.messageLabel();

    // ---------- trip records ----------
    private final JTextField search = Theme.textField();
    private final JComboBox<String> typeFilter = Theme.combo(null, typeFilterOptions());
    private final JComboBox<TripManager.SortOption> sortOrder =
            new JComboBox<>(TripManager.SortOption.values());
    private final ReadOnlyTableModel model =
            new ReadOnlyTableModel("#", "From", "To", "Passenger Type", "Fare");
    private final JTable table = new JTable(model);
    private final JLabel countLabel = Theme.muted(" ");
    private final JLabel listMessage = Theme.messageLabel();
    private final JButton clearButton = Theme.dangerButton("Clear All Trips");

    // the trips currently in the table, row by row
    private final List<TripRecord> shown = new ArrayList<>();

    /** The Trip Viewer page. */
    public TripViewerPanel(User user) {

        super("Passenger Trip Records", "Track passenger trips and collections.");

        addGuestNotice(user, "Guest view. Records you add here are temporary and "
                + "disappear when you log out. Create an account to keep them.");

        addSection(buildSummary());
        addSection(buildRecordForm());
        addSection(buildRecords());
    }

    /** The signed-in account's trips. */
    private static TripManager trips() {
        return JeepSyncSystem.getTripManager();
    }

    /** "All types" plus each passenger type. */
    private static List<String> typeFilterOptions() {

        List<String> options = new ArrayList<>();
        options.add(ALL_TYPES);
        options.addAll(PassengerType.labels());

        return options;
    }

    // ======================================================
    //  LAYOUT
    // ======================================================

    private JPanel buildSummary() {

        JPanel row = new JPanel(new GridLayout(1, 2, 20, 0));
        row.setOpaque(false);

        row.add(Theme.statCard(Theme.statTitle("Total Passengers"), totalPassengers,
                Theme.statNote("Recorded trips")));
        row.add(Theme.statCard(Theme.statTitle("Total Collection"), totalCollection,
                Theme.statNote("Fares collected")));

        // the app tour points at the two totals (AppTour)
        return AppTour.mark(row, "tripSummary");
    }

    /** The Record Trip form. */
    private JPanel buildRecordForm() {

        JPanel choices = new JPanel(new GridLayout(1, 3, 16, 0));
        choices.setOpaque(false);
        choices.add(Theme.field("Current Location", origin));
        choices.add(Theme.field("Destination", destination));
        choices.add(Theme.field("Passenger Type", passengerType));

        JButton record = AppTour.mark(Theme.dangerButton("Record Trip"), "recordButton");
        record.addActionListener(e -> recordTrip());

        StackPanel form = new StackPanel();
        form.addRow(Theme.sectionTitle("Record Passenger Trip"));
        form.addRow(choices, 16);
        form.addRow(buildFarePreview(), 20);
        form.addRow(record, 20);
        form.addRow(recordMessage, 10);

        origin.addActionListener(e -> {
            Theme.setOptions(destination, "Select Destination",
                    RouteData.getStops(), Theme.valueOf(origin));
            updatePreview();
        });
        destination.addActionListener(e -> updatePreview());
        passengerType.addActionListener(e -> updatePreview());

        // the marks name the parts the app tour points at (AppTour)
        return AppTour.mark(Theme.card(form), "recordTrip");
    }

    /** The fare shown before recording. */
    private JPanel buildFarePreview() {

        StackPanel text = new StackPanel();
        text.addRow(Theme.label("Fare for this trip", Font.BOLD, 15, Theme.NAVY));
        text.addRow(fareDetail, 4);

        JPanel preview = new JPanel(new BorderLayout(16, 0));
        preview.setBackground(Theme.LIGHT);
        preview.setBorder(Theme.outline(14, 20, 14, 20));
        preview.add(text, BorderLayout.CENTER);
        preview.add(fareAmount, BorderLayout.EAST);

        return preview;
    }

    /** The trip table with its search, filter and sort. */
    private JPanel buildRecords() {

        Theme.styleCombo(sortOrder);

        JPanel toolbar = AppTour.mark(new JPanel(new GridBagLayout()), "tripToolbar");
        toolbar.setOpaque(false);
        addToolbarItem(toolbar, Theme.field("Search", AppTour.mark(search, "tripSearch")), 0, 1.0);
        addToolbarItem(toolbar, Theme.field("Passenger Type", typeFilter), 1, 0.35);
        addToolbarItem(toolbar, Theme.field("Sort By", sortOrder), 2, 0.35);

        Theme.styleTable(table);
        Theme.alignLeft(table, 1, 2);
        table.getColumnModel().getColumn(0).setMaxWidth(70);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);

        JButton edit = Theme.primaryButton("Edit Selected");
        JButton delete = Theme.secondaryButton("Delete Selected");

        edit.addActionListener(e -> editSelected());
        delete.addActionListener(e -> deleteSelected());
        clearButton.addActionListener(e -> clearAll());

        // double-click a row to edit it
        Theme.onDoubleClick(table, this::editSelected);

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        buttons.setOpaque(false);
        buttons.add(edit);
        buttons.add(delete);
        buttons.add(AppTour.mark(clearButton, "clearTrips"));

        JPanel footer = AppTour.mark(new JPanel(new BorderLayout()), "tripFooter");
        footer.setOpaque(false);
        footer.add(countLabel, BorderLayout.WEST);
        footer.add(buttons, BorderLayout.EAST);

        StackPanel records = new StackPanel();
        records.addRow(AppTour.mark(Theme.sectionTitle("Trip Records"), "tripTitle"));
        records.addRow(toolbar, 14);
        records.addRow(Theme.scrollTable(AppTour.mark(table, "tripTable"), 8), 14);
        records.addRow(footer, 14);
        records.addRow(listMessage, 8);

        Theme.onTextChange(search, this::updateTable);
        typeFilter.addActionListener(e -> updateTable());
        sortOrder.addActionListener(e -> updateTable());

        return Theme.card(records);
    }

    static void addToolbarItem(JPanel toolbar, JComponent item, int column, double weight) {

        GridBagConstraints c = new GridBagConstraints();

        c.gridx = column;
        c.gridy = 0;
        c.weightx = weight;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.insets = new Insets(0, column == 0 ? 0 : 12, 0, 0);

        toolbar.add(item, c);
    }

    // ======================================================
    //  RECORD A TRIP
    // ======================================================

    private void updatePreview() {

        String from = Theme.valueOf(origin);
        String to = Theme.valueOf(destination);
        String type = Theme.valueOf(passengerType);

        if (from == null || to == null || type == null) {

            fareAmount.setText(Format.peso(0));
            fareDetail.setText(from == null ? "Select a location, destination and passenger type."
                    : to == null ? "Select a destination."
                    : "Select a passenger type.");
            return;
        }

        try {
            PassengerType passenger = PassengerType.fromLabel(type);

            fareAmount.setText(Format.peso(RouteData.calculateFare(from, to, passenger)));
            fareDetail.setText(from + " \u2192 " + to + " \u00B7 "
                    + RouteData.getDistance(from, to) + " km \u00B7 "
                    + (passenger.isDiscounted() ? "Discounted fare" : "Regular fare"));

        } catch (InvalidInputException e) {

            fareAmount.setText(Format.peso(0));
            fareDetail.setText(e.getMessage());
        }
    }

    /** Saves a new trip. */
    private void recordTrip() {

        Theme.clear(recordMessage);

        try {
            String from = requireChoice(origin, "Please complete all fields.");
            String to = requireChoice(destination, "Please complete all fields.");
            PassengerType type = PassengerType.fromLabel(
                    requireChoice(passengerType, "Please complete all fields."));

            TripRecord trip = trips().addTrip(from, to, type);

            // ready for the next passenger
            origin.setSelectedIndex(0);
            passengerType.setSelectedIndex(0);
            updateTable();

            Theme.success(recordMessage, "Trip recorded: " + trip.getOrigin() + " \u2192 "
                    + trip.getDestination() + ", " + trip.getPassengerType() + ", "
                    + Format.peso(trip.getFare()) + ".");

        } catch (InvalidInputException e) {

            Theme.error(recordMessage, e.getMessage());

        } catch (DataStorageException e) {

            Theme.error(recordMessage, "The trip could not be saved. " + e.getMessage());
        }
    }

    // ======================================================
    //  TRIP RECORDS
    // ======================================================

    private void updateTable() {

        TripManager manager = trips();

        if (manager == null) {
            return;   // not signed in (window closing)
        }

        String typeChoice = (String) typeFilter.getSelectedItem();
        PassengerType type = typeChoice == null || ALL_TYPES.equals(typeChoice)
                ? null : PassengerType.fromLabel(typeChoice);

        shown.clear();
        shown.addAll(manager.search(search.getText(), type));
        TripManager.sort(shown, (TripManager.SortOption) sortOrder.getSelectedItem());

        model.setRowCount(0);

        for (int i = 0; i < shown.size(); i++) {

            TripRecord trip = shown.get(i);

            model.addRow(new Object[] {
                    i + 1, trip.getOrigin(), trip.getDestination(),
                    trip.getPassengerType().getLabel(), Format.peso(trip.getFare())
            });
        }

        int total = manager.getTotalPassengers();

        totalPassengers.setText(String.valueOf(total));
        totalCollection.setText(Format.peso(manager.getTotalCollection()));

        countLabel.setText(total == 0 ? "No trips recorded yet."
                : shown.size() == total ? "Total " + Format.plural(total, "trip")
                : "Showing " + shown.size() + " of " + Format.plural(total, "trip"));

        clearButton.setEnabled(total > 0);
    }

    /** The trip in the selected row, or null. */
    private TripRecord selectedTrip() {

        int row = table.getSelectedRow();

        if (row < 0) {
            Theme.info(listMessage, "Select a trip in the table first.");
            return null;
        }

        return shown.get(row);
    }

    /** Opens the selected trip for editing. */
    private void editSelected() {

        Theme.clear(listMessage);

        TripRecord trip = selectedTrip();

        if (trip != null && TripDialog.edit(this, trip)) {
            updateTable();
            Theme.success(listMessage, "Trip updated.");
        }
    }

    /** Asks, then deletes the selected trip. */
    private void deleteSelected() {

        Theme.clear(listMessage);

        TripRecord trip = selectedTrip();

        if (trip == null) {
            return;
        }

        int answer = JOptionPane.showConfirmDialog(this,
                "Delete the trip " + trip.getOrigin() + " \u2192 " + trip.getDestination()
                        + " (" + Format.peso(trip.getFare()) + ")?",
                "Delete trip?", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);

        if (answer != JOptionPane.YES_OPTION) {
            return;
        }

        try {
            trips().deleteTrip(trip.getId());
            updateTable();
            Theme.success(listMessage, "Trip deleted.");

        } catch (DataStorageException e) {

            Theme.error(listMessage, "The trip could not be deleted. " + e.getMessage());
        }
    }

    /** Asks, then deletes every trip. */
    private void clearAll() {

        Theme.clear(listMessage);

        int count = trips().getTotalPassengers();

        int answer = JOptionPane.showConfirmDialog(this,
                "This deletes all " + Format.plural(count, "trip record")
                        + " and resets the totals. This cannot be undone.",
                "Clear all trips?", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);

        if (answer != JOptionPane.YES_OPTION) {
            return;
        }

        try {
            trips().clearTrips();
            updateTable();
            Theme.success(listMessage, "All trip records cleared.");

        } catch (DataStorageException e) {

            Theme.error(listMessage, "The trips could not be cleared. " + e.getMessage());
        }
    }

    /** Shows the latest trips. */
    @Override
    public void refresh() {
        updateTable();
    }
}
