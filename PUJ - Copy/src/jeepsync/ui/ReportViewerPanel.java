package jeepsync.ui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.border.CompoundBorder;
import javax.swing.border.EmptyBorder;
import javax.swing.border.MatteBorder;

import jeepsync.exception.DataStorageException;
import jeepsync.exception.InvalidInputException;
import jeepsync.model.DailyReport;
import jeepsync.model.Driver;
import jeepsync.model.Jeepney;
import jeepsync.model.Owner;
import jeepsync.model.PassengerType;
import jeepsync.model.SavedReport;
import jeepsync.model.User;
import jeepsync.service.JeepSyncSystem;
import jeepsync.service.ReportGenerator;
import jeepsync.service.ReportViewer;
import jeepsync.util.Format;

/**
 * Report Viewer page: today's fare collection, expenses and boundary
 * settlement, the owner's jeepneys, and saved daily reports.
 * The rules for who can do what are in jeepsync.service.ReportViewer.
 */
public class ReportViewerPanel extends BasePanel {

    private static final long serialVersionUID = 1L;

    private final User user;
    private final ReportViewer viewer;

    private DailyReport report;
    private final List<Jeepney> jeepneys = new ArrayList<>();
    private final List<SavedReport> savedReports = new ArrayList<>();

    // ---------- summary cards ----------
    private final JLabel passengersValue = Theme.statValue("0");
    private final JLabel collectionValue = Theme.statValue(Format.peso(0));
    private final JLabel discountNote = Theme.statNote(" ");
    private final JLabel expensesValue = Theme.statValue(Format.peso(0));
    private final JLabel boundaryValue = Theme.statValue(Format.peso(0));
    private final JLabel boundaryNote = Theme.statNote(" ");
    private final JLabel incomeTitle = Theme.statTitle("Driver Income");
    private final JLabel incomeValue = Theme.statValue(Format.peso(0));
    private final JLabel statusBadge = Theme.badge();
    private final JLabel statusNote = Theme.statNote(" ");

    // ---------- owner: one row per jeepney ----------
    private final JLabel jeepneyHelp = Theme.note("", PAGE_TEXT_WIDTH);
    private final ReadOnlyTableModel jeepneyModel = new ReadOnlyTableModel(
            "Driver", "Passengers", "Collection", "Expenses", "Boundary", "Driver Income", "Status");
    private final JTable jeepneyTable = new JTable(jeepneyModel);
    private final JLabel jeepneyMessage = Theme.messageLabel();

    // ---------- boundary settlement ----------
    private final JLabel sCollection = settlementValue();
    private final JLabel sExpenses = settlementValue();
    private final JLabel sNet = settlementValue();
    private final JLabel sBoundaryLabel = settlementLabel("Less: Boundary Fee (to Owner)");
    private final JLabel sBoundary = settlementValue();
    private final JLabel sIncomeLabel = settlementLabel("Driver Income");
    private final JLabel sIncome = settlementValue();
    private final JLabel settlementNote = Theme.note("", HALF_TEXT_WIDTH);

    private final JPanel ownerPicker;
    private final JComboBox<String> ownerSelect = Theme.combo(null, Collections.<String>emptyList());
    private final List<String> ownerChoices = new ArrayList<>();   // username behind each option
    private boolean fillingOwnerSelect;

    private final JTextField feeField = Theme.textField();
    private final JButton updateFeeButton = Theme.primaryButton("Update Boundary Fee");
    private final JLabel feeHelp = Theme.note("", HALF_TEXT_WIDTH);
    private final JLabel feeMessage = Theme.messageLabel();

    // ---------- passenger types ----------
    private final ReadOnlyTableModel typeModel =
            new ReadOnlyTableModel("Type", "Passengers", "Collected", "Discount Given");

    // ---------- today's receipt and saved reports ----------
    private final JLabel receiptNote = Theme.muted(" ");
    private final JLabel savedHelp = Theme.note("", PAGE_TEXT_WIDTH);
    private final ReadOnlyTableModel savedModel = new ReadOnlyTableModel(
            "Date", "Driver", "Passengers", "Collection", "Expenses", "Boundary", "Driver Income", "Status");
    private final JTable savedTable = new JTable(savedModel);
    private final JLabel savedMessage = Theme.messageLabel();

    /** The Report Viewer page. */
    public ReportViewerPanel(User user) {

        super("Report Viewer", "Daily fare collection, operational expenses, and boundary settlement");

        this.user = user;
        this.viewer = new ReportViewer(user);   // commuters are refused here

        addGuestNotice(user, "Guest view. This report only uses the trips and expenses you "
                + "entered as a guest. They're temporary and disappear when you log out.");

        // the marks name the parts the app tour points at (AppTour)
        ownerPicker = Theme.field("Jeepney Owner", AppTour.mark(ownerSelect, "ownerSelect"));
        AppTour.mark(feeField, "feeField");

        addSection(buildSummary());

        if (viewer.isOwner()) {
            addSection(buildJeepneys());
        }

        addSection(buildSettlementRow());
        addSection(buildReceipt());
        addSection(buildSavedReports());
    }

    // ======================================================
    //  LAYOUT
    // ======================================================

    private JPanel buildSummary() {

        JPanel grid = AppTour.mark(new JPanel(new GridLayout(2, 3, 20, 20)), "reportCards");
        grid.setOpaque(false);

        grid.add(Theme.statCard(Theme.statTitle("Total Passengers"), passengersValue,
                Theme.statNote("Recorded today")));
        grid.add(Theme.statCard(Theme.statTitle("Total Collection"), collectionValue, discountNote));
        grid.add(Theme.statCard(Theme.statTitle("Operational Expenses"), expensesValue,
                Theme.statNote("Fuel, maintenance and others")));
        grid.add(Theme.statCard(Theme.statTitle("Boundary Fee"), boundaryValue, boundaryNote));
        grid.add(Theme.statCard(incomeTitle, incomeValue, Theme.statNote("After expenses and boundary")));
        grid.add(Theme.statCard(Theme.statTitle("Settlement Status"),
                Theme.centered(statusBadge), statusNote));

        return grid;
    }

    /** The owner's table of jeepneys. */
    private JPanel buildJeepneys() {

        Theme.styleTable(jeepneyTable);
        Theme.alignLeft(jeepneyTable, 0);
        Theme.statusColumn(jeepneyTable, 6);
        jeepneyTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);

        Theme.onDoubleClick(jeepneyTable, this::viewSelectedJeepney);

        JButton view = AppTour.mark(Theme.primaryButton("View Selected Receipt"), "viewJeepney");
        view.addActionListener(e -> viewSelectedJeepney());

        StackPanel content = new StackPanel();
        content.addRow(Theme.sectionTitle("Today's Reports by Jeepney"));
        content.addRow(jeepneyHelp, 6);
        content.addRow(Theme.scrollTable(jeepneyTable, 4), 14);
        content.addRow(rightAligned(view), 14);
        content.addRow(jeepneyMessage, 6);

        return AppTour.mark(Theme.card(content), "jeepneys");
    }

    /** The row with the settlement box. */
    private JPanel buildSettlementRow() {

        JPanel row = new JPanel(new GridLayout(1, 2, 20, 0));
        row.setOpaque(false);

        row.add(buildSettlement());
        row.add(buildPassengerTypes());

        return row;
    }

    /** The boundary fee settlement box. */
    private JPanel buildSettlement() {

        JPanel list = new JPanel(new GridBagLayout());
        list.setOpaque(false);

        int line = 0;
        addSettlementLine(list, line++, settlementLabel("Total Collection"), sCollection, false);
        addSettlementLine(list, line++, settlementLabel("Less: Operational Expenses"), sExpenses, false);
        addSettlementLine(list, line++, boldLabel("Net Collection"), sNet, false);
        addSettlementLine(list, line++, sBoundaryLabel, sBoundary, false);
        addSettlementLine(list, line, sIncomeLabel, sIncome, true);

        sIncomeLabel.setFont(Theme.font(Font.BOLD, 17));
        sIncomeLabel.setForeground(Theme.BLUE);
        sIncome.setFont(Theme.font(Font.BOLD, 17));

        JPanel noteBox = new JPanel(new BorderLayout());
        noteBox.setBackground(Theme.LIGHT);
        noteBox.setBorder(Theme.outline(12, 14, 12, 14));
        noteBox.add(settlementNote);

        updateFeeButton.addActionListener(e -> updateBoundaryFee());
        feeField.addActionListener(e -> updateBoundaryFee());   // Enter key

        ownerSelect.addActionListener(e -> {
            if (!fillingOwnerSelect) {
                chooseOwner();
            }
        });

        StackPanel content = new StackPanel();
        content.addRow(Theme.sectionTitle("Boundary Settlement"));
        content.addRow(list, 10);
        content.addRow(noteBox, 16);
        content.addRow(ownerPicker, 18);
        content.addRow(Theme.field("Fixed Daily Boundary Fee (PHP)", feeField), 14);
        content.addRow(feeHelp, 6);
        content.addRow(updateFeeButton, 14);
        content.addRow(feeMessage, 8);

        return AppTour.mark(Theme.card(content), "settlement");
    }

    /** The table by passenger type. */
    private JPanel buildPassengerTypes() {

        JTable table = new JTable(typeModel);
        Theme.styleTable(table);
        Theme.alignLeft(table, 0);
        table.setRowSelectionAllowed(false);
        table.getColumnModel().getColumn(0).setPreferredWidth(140);   // "Senior Citizen"
        table.getColumnModel().getColumn(3).setPreferredWidth(120);

        StackPanel content = new StackPanel();
        content.addRow(Theme.sectionTitle("Collection by Passenger Type"));
        content.addRow(Theme.fullTable(table), 14);
        content.addRow(Theme.note("Students, senior citizens, and PWDs pay the regulated "
                + "discounted fare. Discount Given is the difference from the regular fare.",
                HALF_TEXT_WIDTH), 12);

        // the marks name the parts the app tour points at (AppTour)
        return AppTour.mark(Theme.card(content), "typeTable");
    }

    /** The receipt box. */
    private JPanel buildReceipt() {

        JButton view = AppTour.mark(Theme.primaryButton("View Receipt"), "viewReceipt");
        view.addActionListener(e -> viewTodayReceipt());

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        buttons.setOpaque(false);
        buttons.add(view);

        if (viewer.isDriver()) {
            JButton save = Theme.accentButton("Save Today's Report");
            save.addActionListener(e -> saveTodayReport(this));
            buttons.add(save);
        }

        StackPanel text = new StackPanel();
        text.addRow(Theme.sectionTitle("Today's Receipt"));
        text.addRow(receiptNote, 4);

        JPanel content = new JPanel(new BorderLayout(20, 0));
        content.setOpaque(false);
        content.add(text, BorderLayout.CENTER);
        content.add(buttons, BorderLayout.EAST);

        return AppTour.mark(Theme.card(content), "receipt");
    }

    /** The table of saved reports. */
    private JPanel buildSavedReports() {

        Theme.styleTable(savedTable);
        Theme.alignLeft(savedTable, 0, 1);
        Theme.statusColumn(savedTable, 7);
        savedTable.getColumnModel().getColumn(0).setPreferredWidth(170);   // "November 18, 2026"
        savedTable.getColumnModel().getColumn(1).setPreferredWidth(150);
        savedTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        Theme.onDoubleClick(savedTable, this::viewSelectedSaved);

        JButton view = AppTour.mark(Theme.primaryButton("View Selected"), "viewSaved");
        JButton delete = Theme.dangerButton("Delete Selected");

        view.addActionListener(e -> viewSelectedSaved());
        delete.addActionListener(e -> deleteSelectedSaved());

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        buttons.setOpaque(false);
        buttons.add(view);
        buttons.add(delete);

        StackPanel content = new StackPanel();
        content.addRow(Theme.sectionTitle("Saved Reports"));
        content.addRow(savedHelp, 6);
        content.addRow(Theme.scrollTable(savedTable, 5), 14);
        content.addRow(buttons, 14);
        content.addRow(savedMessage, 6);

        return AppTour.mark(Theme.card(content), "savedReports");
    }

    // ======================================================
    //  FILLING IN THE FIGURES
    // ======================================================

    @Override
    public void refresh() {

        clearPageError();
        Theme.clear(feeMessage);
        Theme.clear(jeepneyMessage);
        Theme.clear(savedMessage);

        setSubtitle("Daily fare collection, operational expenses, and boundary settlement \u00B7 "
                + Format.longDate(LocalDate.now()));

        try {
            report = viewer.buildTodayReport();

            showSummary();
            showSettlement();
            showPassengerTypes();
            showJeepneys();

        } catch (DataStorageException e) {

            showPageError("Some records could not be loaded. " + e.getMessage());
        }

        setupBoundaryFee();
        showSavedReports();

        receiptNote.setText(viewer.isDriver()
                ? "See the full breakdown, then export or save today's report."
                : "See the full breakdown, then export today's report.");
    }

    /** Fills the summary numbers. */
    private void showSummary() {

        boolean owner = viewer.isOwner();
        int count = report.getJeepneyCount();

        passengersValue.setText(String.valueOf(report.getPassengers()));
        collectionValue.setText(Format.peso(report.getTotalCollection()));
        discountNote.setText(Format.peso(report.getTotalDiscounts()) + " in discounts granted");
        expensesValue.setText(Format.peso(report.getTotalExpenses()));
        boundaryValue.setText(Format.peso(report.getBoundaryFee()));

        if (owner) {
            boundaryNote.setText(Format.plural(count, "jeepney") + " \u00D7 "
                    + Format.peso(viewer.getBoundaryFee()));
        } else if (!report.getOwnerName().isEmpty()) {
            boundaryNote.setText("Fixed daily, paid to " + report.getOwnerName());
        } else {
            boundaryNote.setText("Fixed daily, paid to owner");
        }

        incomeTitle.setText(owner ? "Drivers' Income" : "Driver Income");
        incomeValue.setText(Format.peso(report.getDriverIncome()));

        if (owner && count == 0) {

            Theme.setStatus(statusBadge, "NO JEEPNEYS");
            statusNote.setText("No drivers connected yet");

        } else {

            Theme.setStatus(statusBadge, report.getStatus());

            statusNote.setText(owner
                    ? report.getSettledJeepneys() + " of " + Format.plural(count, "jeepney") + " settled"
                    : report.isSettled()
                        ? "Boundary fully covered"
                        : "Short by " + Format.peso(report.getAmountShort()));
        }
    }

    /** Fills the settlement box. */
    private void showSettlement() {

        boolean owner = viewer.isOwner();
        int count = report.getJeepneyCount();

        sCollection.setText(Format.peso(report.getTotalCollection()));
        sExpenses.setText("- " + Format.peso(report.getTotalExpenses()));
        sNet.setText(Format.peso(report.getNetCollection()));
        sBoundaryLabel.setText(owner
                ? "Less: Boundary Fees (" + Format.plural(count, "jeepney") + ")"
                : "Less: Boundary Fee (to Owner)");
        sBoundary.setText("- " + Format.peso(report.getBoundaryFee()));
        sIncomeLabel.setText(owner ? "Drivers' Income" : "Driver Income");
        sIncome.setText(Format.peso(report.getDriverIncome()));
        sIncome.setForeground(report.getDriverIncome() < 0 ? Theme.RED : Theme.BLUE);

        String note;

        if (owner && count == 0) {
            note = "No jeepneys yet. When a driver chooses you as their jeepney owner in their "
                    + "Report Viewer, their trips and expenses are added here.";
        } else if (owner) {
            note = report.isSettled()
                    ? "Settled. Together, your " + Format.plural(count, "jeepney") + " cover the "
                      + Format.peso(report.getBoundaryFee()) + " in boundary fees."
                    : "Unsettled. Together, your " + Format.plural(count, "jeepney") + " are "
                      + Format.peso(report.getAmountShort()) + " short of the "
                      + Format.peso(report.getBoundaryFee()) + " in boundary fees.";
        } else {
            note = report.isSettled()
                    ? "Settled. Today's net collection covers the " + Format.peso(report.getBoundaryFee())
                      + " boundary. The driver keeps " + Format.peso(report.getDriverIncome()) + "."
                    : "Unsettled. The net collection is " + Format.peso(report.getAmountShort())
                      + " short of the " + Format.peso(report.getBoundaryFee())
                      + " boundary fee owed to the owner.";
        }

        Theme.setNote(settlementNote, note, HALF_TEXT_WIDTH);
    }

    /** Fills the passenger-type table. */
    private void showPassengerTypes() {

        typeModel.setRowCount(0);

        for (PassengerType type : PassengerType.values()) {

            typeModel.addRow(new Object[] {
                    type.getLabel(), report.getPassengers(type),
                    Format.peso(report.getCollection(type)), Format.peso(report.getDiscount(type))
            });
        }

        typeModel.addRow(new Object[] {
                "Total", report.getPassengers(),
                Format.peso(report.getTotalCollection()), Format.peso(report.getTotalDiscounts())
        });
    }

    /** Fills the jeepney table. */
    private void showJeepneys() throws DataStorageException {

        if (!viewer.isOwner()) {
            return;
        }

        jeepneys.clear();
        jeepneys.addAll(viewer.getJeepneys());
        jeepneyModel.setRowCount(0);

        for (Jeepney jeepney : jeepneys) {

            DailyReport r = viewer.buildJeepneyReport(jeepney);

            jeepneyModel.addRow(new Object[] {
                    jeepney.getDriver().getFullName(), r.getPassengers(),
                    Format.peso(r.getTotalCollection()), Format.peso(r.getTotalExpenses()),
                    Format.peso(r.getBoundaryFee()), Format.peso(r.getDriverIncome()), r.getStatus()
            });
        }

        Theme.setNote(jeepneyHelp, jeepneys.isEmpty()
                ? "No drivers have chosen you as their jeepney owner yet. "
                  + "Drivers choose their owner in their own Report Viewer."
                : "Live figures from each of your " + Format.plural(jeepneys.size(), "jeepney")
                  + ", based on what each driver has recorded.", PAGE_TEXT_WIDTH);
    }

    // ======================================================
    //  BOUNDARY FEE AND OWNER
    // ======================================================

    private void setupBoundaryFee() {

        boolean editable = viewer.canChangeBoundaryFee();

        feeField.setText(String.format("%.2f", viewer.getBoundaryFee()));
        feeField.setEditable(editable);
        feeField.setBackground(editable ? Color.WHITE : Theme.LIGHT_GRAY);
        updateFeeButton.setVisible(editable);
        ownerPicker.setVisible(viewer.isDriver());

        String help;

        if (viewer.isOwner()) {

            int drivers = viewer.getJeepneys().size();

            help = "As the owner, you set the fixed amount each of your drivers remits every day. "
                    + (drivers == 0 ? "No drivers have chosen you as their owner yet."
                       : Format.plural(drivers, "driver") + (drivers == 1 ? " uses" : " use")
                         + " this fee.");

        } else if (user.isGuest()) {

            help = "Enter any boundary fee to try the settlement. It's cleared when you log out.";

        } else {

            fillOwnerSelect();

            Driver driver = (Driver) user;

            help = driver.drivesForOtherOwner()
                    ? "Enter the fixed daily amount your owner charges."
                    : viewer.getDriverOwner() != null
                        ? "Set by " + viewer.getDriverOwner().getFullName()
                          + ". It updates whenever they change it."
                        : "Choose your jeepney owner above to use their boundary fee.";
        }

        Theme.setNote(feeHelp, help, HALF_TEXT_WIDTH);
        feeHelp.setForeground(Theme.GRAY);
    }

    /** Fills the list of owners. */
    private void fillOwnerSelect() {

        fillingOwnerSelect = true;

        ownerSelect.removeAllItems();
        ownerChoices.clear();

        ownerSelect.addItem("Choose your jeepney owner");
        ownerChoices.add("");

        for (Owner owner : JeepSyncSystem.getUserManager().getOwners()) {
            ownerSelect.addItem(owner.toString());
            ownerChoices.add(owner.getUsername());
        }

        ownerSelect.addItem("Other owner (not in JeepSync)");
        ownerChoices.add(Driver.OTHER_OWNER);

        String chosen = ((Driver) user).getOwnerUsername();
        int index = 0;

        for (int i = 1; i < ownerChoices.size(); i++) {

            if (ownerChoices.get(i).equalsIgnoreCase(chosen)) {
                index = i;
            }
        }

        ownerSelect.setSelectedIndex(index);

        fillingOwnerSelect = false;
    }

    /** Uses the owner picked in the list. */
    private void chooseOwner() {

        int index = ownerSelect.getSelectedIndex();

        if (index <= 0) {
            return;   // "Choose your jeepney owner" is not an owner
        }

        String choice = ownerChoices.get(index);

        try {
            viewer.chooseOwner(choice);
            refresh();

            if (Driver.OTHER_OWNER.equals(choice)) {
                Theme.info(feeMessage, "Type your owner's daily boundary fee, then click Update Boundary Fee.");
                feeField.requestFocusInWindow();
            } else {
                Theme.success(feeMessage, "You now drive for " + viewer.getDriverOwner().getFullName()
                        + ". Boundary fee: " + Format.peso(viewer.getBoundaryFee()) + ".");
            }

        } catch (DataStorageException e) {

            Theme.error(feeMessage, "Your choice could not be saved. " + e.getMessage());
        }
    }

    /** Saves the boundary fee typed in. */
    private void updateBoundaryFee() {

        Theme.clear(feeMessage);

        if (!viewer.canChangeBoundaryFee()) {
            return;
        }

        try {
            double fee = ReportViewer.parseFee(feeField.getText());

            if (fee == viewer.getBoundaryFee()) {
                Theme.info(feeMessage, "No change: the boundary fee is already " + Format.peso(fee) + ".");
                return;
            }

            viewer.setBoundaryFee(feeField.getText());
            refresh();

            Theme.success(feeMessage, "Boundary fee updated to " + Format.peso(fee)
                    + ". Today's settlement has been recalculated.");

        } catch (InvalidInputException e) {

            Theme.error(feeMessage, e.getMessage());

        } catch (DataStorageException e) {

            Theme.error(feeMessage, "The boundary fee could not be saved. " + e.getMessage());
        }
    }

    // ======================================================
    //  RECEIPTS
    // ======================================================

    private void viewTodayReceipt() {

        if (report == null) {
            return;
        }

        ReportDialog dialog = new ReportDialog(this,
                viewer.isOwner() ? "Today's Report \u00B7 All Jeepneys" : "Today's Report",
                ReportGenerator.generateTextReport(report));

        if (viewer.isDriver()) {

            JButton save = Theme.accentButton("Save Today's Report");

            save.addActionListener(e -> {
                if (saveTodayReport(dialog)) {
                    dialog.showSuccess("Saved. You can find it under Saved Reports.");
                    save.setEnabled(false);
                }
            });

            dialog.addButton(save);
        }

        dialog.open();
    }

    /** Shows the report of the selected jeepney. */
    private void viewSelectedJeepney() {

        Theme.clear(jeepneyMessage);

        int row = jeepneyTable.getSelectedRow();

        if (row < 0) {
            Theme.info(jeepneyMessage, "Select a jeepney in the table first.");
            return;
        }

        Jeepney jeepney = jeepneys.get(row);

        try {
            new ReportDialog(this, "Today's Report \u00B7 " + jeepney.getDriver().getFullName(),
                    ReportGenerator.generateTextReport(viewer.buildJeepneyReport(jeepney))).open();

        } catch (DataStorageException e) {

            Theme.error(jeepneyMessage, "That jeepney's records could not be loaded. " + e.getMessage());
        }
    }

    /** Driver saves (submits) today's report. Returns true when it was saved. */
    private boolean saveTodayReport(Component parent) {

        if (viewer.hasSavedReportToday()) {

            int answer = JOptionPane.showConfirmDialog(parent,
                    "You already saved a report today. Replace it with the latest figures?",
                    "Replace today's report?", JOptionPane.YES_NO_OPTION);

            if (answer != JOptionPane.YES_OPTION) {
                return false;
            }
        }

        try {
            SavedReport saved = viewer.saveTodayReport();

            showSavedReports();
            Theme.success(savedMessage, "Today's report has been saved as " + saved.getReference() + ".");

            return true;

        } catch (DataStorageException e) {

            JOptionPane.showMessageDialog(parent, "The report could not be saved.\n" + e.getMessage(),
                    "JeepSync", JOptionPane.ERROR_MESSAGE);

            return false;
        }
    }

    // ======================================================
    //  SAVED REPORTS
    // ======================================================

    private void showSavedReports() {

        savedReports.clear();
        savedReports.addAll(viewer.getSavedReports());
        savedModel.setRowCount(0);

        for (SavedReport r : savedReports) {

            savedModel.addRow(new Object[] {
                    Format.longDate(r.getDate()), r.getDriverName(), r.getPassengers(),
                    Format.peso(r.getTotalCollection()), Format.peso(r.getTotalExpenses()),
                    Format.peso(r.getBoundaryFee()), Format.peso(r.getDriverIncome()), r.getStatus()
            });
        }

        String help;

        if (viewer.isOwner()) {
            help = "Daily reports submitted by your drivers. You can view or delete any of them.";
        } else if (user.isGuest()) {
            help = "Guests can't save reports. Create a driver account to keep your daily reports.";
        } else {
            help = "Reports you have saved. Save today's report at the end of your shift, "
                    + "or delete a report you no longer need.";
        }

        Theme.setNote(savedHelp, help, PAGE_TEXT_WIDTH);
        savedHelp.setForeground(Theme.GRAY);
    }

    /** The saved report in the selected row, or null. */
    private SavedReport selectedSaved() {

        int row = savedTable.getSelectedRow();

        if (row < 0) {
            Theme.info(savedMessage, "Select a saved report in the table first.");
            return null;
        }

        return savedReports.get(row);
    }

    /** Opens the selected saved report. */
    private void viewSelectedSaved() {

        Theme.clear(savedMessage);

        SavedReport saved = selectedSaved();

        if (saved == null) {
            return;
        }

        ReportDialog dialog = new ReportDialog(this,
                "Saved Report \u00B7 " + saved.getDriverName(), saved.getReportText());

        JButton delete = Theme.dangerButton("Delete Report");

        delete.addActionListener(e -> {
            if (deleteSaved(dialog, saved)) {
                dialog.dispose();
            }
        });

        dialog.addButton(delete);
        dialog.open();
    }

    /** Deletes the selected saved report. */
    private void deleteSelectedSaved() {

        Theme.clear(savedMessage);

        SavedReport saved = selectedSaved();

        if (saved != null) {
            deleteSaved(this, saved);
        }
    }

    /** Asks, then deletes a saved report. */
    private boolean deleteSaved(Component parent, SavedReport saved) {

        int answer = JOptionPane.showConfirmDialog(parent,
                "Delete the " + Format.longDate(saved.getDate()) + " report of "
                        + saved.getDriverName() + "?\nThis cannot be undone.",
                "Delete this report?", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);

        if (answer != JOptionPane.YES_OPTION) {
            return false;
        }

        try {
            viewer.deleteReport(saved);
            showSavedReports();
            Theme.success(savedMessage, "Report deleted.");

            return true;

        } catch (DataStorageException e) {

            Theme.error(savedMessage, "The report could not be deleted. " + e.getMessage());

            return false;
        }
    }

    // ======================================================
    //  SMALL HELPERS
    // ======================================================

    private static JLabel settlementLabel(String text) {
        return Theme.label(text, Font.PLAIN, 15, Theme.TEXT);
    }

    /** A bold label. */
    private static JLabel boldLabel(String text) {
        return Theme.label(text, Font.BOLD, 15, Theme.TEXT);
    }

    /** A label for a settlement amount. */
    private static JLabel settlementValue() {
        return Theme.label(" ", Font.BOLD, 15, Theme.NAVY);
    }

    /** One "label ........ amount" line with a dashed-looking separator under it. */
    private static void addSettlementLine(JPanel list, int line, JLabel label, JLabel value,
                                          boolean total) {

        JPanel row = new JPanel(new BorderLayout(12, 0));
        row.setOpaque(false);
        row.setBorder(new CompoundBorder(
                total ? new MatteBorder(2, 0, 0, 0, Theme.LINE_STRONG)
                      : new MatteBorder(0, 0, 1, 0, Theme.BORDER),
                new EmptyBorder(9, 0, 9, 0)));
        row.add(label, BorderLayout.WEST);
        row.add(value, BorderLayout.EAST);

        GridBagConstraints c = new GridBagConstraints();
        c.gridx = 0;
        c.gridy = line;
        c.weightx = 1;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.insets = new Insets(0, 0, 0, 0);

        list.add(row, c);
    }

    /** Puts a button on the right. */
    private static JPanel rightAligned(JButton button) {

        JPanel row = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        row.setOpaque(false);
        row.add(button);

        return row;
    }
}
