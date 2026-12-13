package jeepsync.ui;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.io.File;
import java.util.ArrayList;
import java.util.List;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.filechooser.FileNameExtensionFilter;

import jeepsync.exception.DataStorageException;
import jeepsync.model.Expense;
import jeepsync.model.User;
import jeepsync.service.ExpenseManager;
import jeepsync.service.JeepSyncSystem;
import jeepsync.util.Format;

/** Expense Viewer: record, search, sort, edit, delete and export expenses. */
public class ExpenseViewerPanel extends BasePanel {

    private static final long serialVersionUID = 1L;

    // ---------- summary ----------
    private final JLabel totalExpenses = Theme.statValue(Format.peso(0));
    private final JLabel expenseNote = Theme.statNote(" ");
    private final JLabel expenseCount = Theme.statValue("0");

    // ---------- records ----------
    private final JTextField search = Theme.textField();
    private final JComboBox<ExpenseManager.SortOption> sortOrder =
            new JComboBox<>(ExpenseManager.SortOption.values());
    private final ReadOnlyTableModel model = new ReadOnlyTableModel(
            "#", "Date", "Description", "Payment", "Amount");
    private final JTable table = new JTable(model);
    private final JLabel countLabel = Theme.muted(" ");
    private final JLabel message = Theme.messageLabel();

    private final List<Expense> shown = new ArrayList<>();

    /** The Expense Viewer page. */
    public ExpenseViewerPanel(User user) {

        super("Expense Viewer", "View your daily operational expenses and monitor spending.");

        addGuestNotice(user, "Guest view. Records you add here are temporary and "
                + "disappear when you log out. Create an account to keep them.");

        addSection(buildSummary());
        addSection(buildRecords());
    }

    /** The signed-in account's expenses. */
    private static ExpenseManager expenses() {
        return JeepSyncSystem.getExpenseManager();
    }

    // ======================================================
    //  LAYOUT
    // ======================================================

    private JPanel buildSummary() {

        JPanel row = new JPanel(new GridLayout(1, 2, 20, 0));
        row.setOpaque(false);

        row.add(Theme.statCard(Theme.statTitle("Total Expenses"), totalExpenses, expenseNote));
        row.add(Theme.statCard(Theme.statTitle("Total Transactions"), expenseCount,
                Theme.statNote("Recorded expense entries")));

        // the app tour points at the two totals (AppTour)
        return AppTour.mark(row, "expenseSummary");
    }

    /** The expense table with its search and buttons. */
    private JPanel buildRecords() {

        // the marks name the parts the app tour points at (AppTour)
        JButton add = AppTour.mark(Theme.accentButton("+ Add Expense"), "addExpense");
        JButton export = Theme.primaryButton("Export CSV");

        add.addActionListener(e -> addExpense());
        export.addActionListener(e -> exportCsv());

        StackPanel heading = new StackPanel();
        heading.addRow(Theme.sectionTitle("Expense Records"));
        heading.addRow(Theme.muted("Daily fuel, maintenance, and other operating expenses."), 4);

        JPanel headerButtons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        headerButtons.setOpaque(false);
        headerButtons.add(add);
        headerButtons.add(export);

        JPanel header = AppTour.mark(new JPanel(new BorderLayout()), "expenseHeader");
        header.setOpaque(false);
        header.add(heading, BorderLayout.CENTER);
        header.add(headerButtons, BorderLayout.EAST);

        Theme.styleCombo(sortOrder);

        JPanel toolbar = AppTour.mark(new JPanel(new GridBagLayout()), "expenseToolbar");
        toolbar.setOpaque(false);
        TripViewerPanel.addToolbarItem(toolbar, Theme.field("Search", AppTour.mark(search, "expenseSearch")), 0, 1.0);
        TripViewerPanel.addToolbarItem(toolbar, Theme.field("Sort By", sortOrder), 1, 0.35);

        Theme.styleTable(table);
        Theme.alignLeft(table, 1, 2);
        table.getColumnModel().getColumn(0).setMaxWidth(70);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);

        // double-click a row to edit it
        Theme.onDoubleClick(table, this::editSelected);

        JButton edit = Theme.primaryButton("Edit Selected");
        JButton delete = Theme.dangerButton("Delete Selected");

        edit.addActionListener(e -> editSelected());
        delete.addActionListener(e -> deleteSelected());

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        buttons.setOpaque(false);
        buttons.add(edit);
        buttons.add(delete);

        JPanel footer = new JPanel(new BorderLayout());
        footer.setOpaque(false);
        footer.add(countLabel, BorderLayout.WEST);
        footer.add(buttons, BorderLayout.EAST);

        StackPanel records = new StackPanel();
        records.addRow(header);
        records.addRow(toolbar, 16);
        records.addRow(Theme.scrollTable(AppTour.mark(table, "expenseTable"), 8), 14);
        records.addRow(footer, 14);
        records.addRow(message, 8);

        Theme.onTextChange(search, this::updateTable);
        sortOrder.addActionListener(e -> updateTable());

        return Theme.card(records);
    }

    // ======================================================
    //  TABLE
    // ======================================================

    private void updateTable() {

        ExpenseManager manager = expenses();

        if (manager == null) {
            return;   // not signed in (window closing)
        }

        shown.clear();
        shown.addAll(manager.search(search.getText()));
        ExpenseManager.sort(shown, (ExpenseManager.SortOption) sortOrder.getSelectedItem());

        model.setRowCount(0);

        for (int i = 0; i < shown.size(); i++) {

            Expense expense = shown.get(i);

            model.addRow(new Object[] {
                    i + 1, expense.getDateText(), expense.getDescription(),
                    expense.getPaymentMethod(), Format.peso(expense.getAmount())
            });
        }

        int total = manager.getTotalTransactions();

        totalExpenses.setText(Format.peso(manager.getTotalExpenses()));
        expenseNote.setText("Today " + Format.peso(manager.getTodayExpenses()));
        expenseCount.setText(String.valueOf(total));

        countLabel.setText(total == 0 ? "No expenses recorded yet."
                : shown.size() == total ? "Total " + Format.plural(total, "expense")
                : "Showing " + shown.size() + " of " + Format.plural(total, "expense"));
    }

    /** The expense in the selected row, or null. */
    private Expense selectedExpense() {

        int row = table.getSelectedRow();

        if (row < 0) {
            Theme.info(message, "Select an expense in the table first.");
            return null;
        }

        return shown.get(row);
    }

    // ======================================================
    //  ACTIONS
    // ======================================================

    private void addExpense() {

        Theme.clear(message);

        if (ExpenseDialog.addNew(this)) {
            updateTable();
            Theme.success(message, "Expense recorded.");
        }
    }

    /** Opens the selected expense for editing. */
    private void editSelected() {

        Theme.clear(message);

        Expense expense = selectedExpense();

        if (expense != null && ExpenseDialog.edit(this, expense)) {
            updateTable();
            Theme.success(message, "Expense updated.");
        }
    }

    /** Asks, then deletes the selected expense. */
    private void deleteSelected() {

        Theme.clear(message);

        Expense expense = selectedExpense();

        if (expense == null) {
            return;
        }

        int answer = JOptionPane.showConfirmDialog(this,
                "Delete \"" + expense.getDescription() + "\" ("
                        + Format.peso(expense.getAmount()) + ")?",
                "Delete expense?", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);

        if (answer != JOptionPane.YES_OPTION) {
            return;
        }

        try {
            expenses().removeExpense(expense.getReferenceNo());
            updateTable();
            Theme.success(message, "Expense deleted.");

        } catch (DataStorageException e) {

            Theme.error(message, "The expense could not be deleted. " + e.getMessage());
        }
    }

    /** Saves the expenses as a CSV file. */
    private void exportCsv() {

        Theme.clear(message);

        if (expenses().getTotalTransactions() == 0) {
            Theme.info(message, "No expenses available to export.");
            return;
        }

        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Export expenses");
        chooser.setFileFilter(new FileNameExtensionFilter("CSV file (*.csv)", "csv"));
        chooser.setSelectedFile(new File("Expense_Records.csv"));

        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }

        File file = chooser.getSelectedFile();

        if (!file.getName().toLowerCase().endsWith(".csv")) {
            file = new File(file.getParentFile(), file.getName() + ".csv");
        }

        try {
            expenses().exportToCsv(file);
            Theme.success(message, "Expenses exported to " + file.getName() + ".");

        } catch (DataStorageException e) {

            Theme.error(message, "Could not export. " + e.getMessage());
        }
    }

    /** Shows the latest expenses. */
    @Override
    public void refresh() {
        updateTable();
    }
}
