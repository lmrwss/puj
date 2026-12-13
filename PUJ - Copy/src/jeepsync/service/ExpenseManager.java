package jeepsync.service;

import java.io.File;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

import jeepsync.data.Storage;
import jeepsync.data.Table;
import jeepsync.data.TextFileStore;
import jeepsync.exception.DataStorageException;
import jeepsync.exception.InvalidInputException;
import jeepsync.model.Expense;

/**
 * The expenses of one account: add, edit, delete, search, sort, total
 * and export them.
 *
 * Loading and saving (the "expenses" table) come from RecordManager.
 * A guest's ExpenseManager is temporary: nothing is saved.
 */
public class ExpenseManager extends RecordManager<Expense> {

    /** Sort orders offered in the Expense Viewer. */
    public enum SortOption {

        NEWEST("Newest first"),
        AMOUNT_HIGH("Amount: high to low"),
        AMOUNT_LOW("Amount: low to high"),
        DESCRIPTION("Description A\u2013Z");

        private final String label;

        SortOption(String label) {
            this.label = label;
        }

        /** Shows the label in the sort list. */
        @Override
        public String toString() {
            return label;
        }
    }

    /** Expenses saved for an account. */
    public ExpenseManager(String accountUsername, Storage storage) {
        super(accountUsername, storage);
    }

    /** Overloaded: temporary expenses (guests), kept in memory only. */
    public ExpenseManager() {
        this(null, null);
    }

    /** The database table for expenses. */
    @Override
    protected Table table() {
        return Table.EXPENSES;
    }

    /** Turns a saved row back into an Expense (null if damaged). */
    @Override
    protected Expense parse(String[] fields) {

        // lines saved with the old category field are read the same way
        String[] f = table().toColumns(fields);

        try {
            return new Expense(LocalDate.parse(f[0]), f[1], f[2], f[3],
                               Double.parseDouble(f[4]), f[5]);

        } catch (NumberFormatException | DateTimeParseException
                 | ArrayIndexOutOfBoundsException e) {

            return null;   // damaged line
        }
    }

    // ======================================================
    //  ADD, EDIT, DELETE
    // ======================================================

    public Expense addExpense(String description, String paymentMethod, String amountText)
            throws InvalidInputException, DataStorageException {

        double amount = parseAmount(amountText);

        return addRecord(new Expense(requireDescription(description), paymentMethod, amount));
    }

    /** Changes an expense; it keeps its date, reference number and status. */
    public Expense updateExpense(String referenceNo, String description,
                                 String paymentMethod, String amountText)
            throws InvalidInputException, DataStorageException {

        int index = indexOf(referenceNo);

        if (index < 0) {
            throw new InvalidInputException("That expense no longer exists.");
        }

        double amount = parseAmount(amountText);
        Expense old = records().get(index);

        return replaceRecord(index, new Expense(old.getDate(), requireDescription(description),
                paymentMethod, old.getReferenceNo(), amount, old.getStatus()));
    }

    /** Deletes the expense with this reference number. */
    public boolean removeExpense(String referenceNo) throws DataStorageException {

        int index = indexOf(referenceNo);

        if (index < 0) {
            return false;
        }

        removeRecord(index);

        return true;
    }

    /** Deletes every expense. */
    public void clearExpenses() throws DataStorageException {
        removeAllRecords();
    }

    // ======================================================
    //  VIEW, SEARCH, SORT
    // ======================================================

    public List<Expense> getExpenses() {
        return copyOfRecords();
    }

    /** Expenses whose description contains the text (linear search). */
    public List<Expense> search(String text) {

        String query = text == null ? "" : text.trim().toLowerCase();
        List<Expense> results = new ArrayList<>();

        for (Expense expense : records()) {

            if (query.isEmpty() || expense.getDescription().toLowerCase().contains(query)) {
                results.add(expense);
            }
        }

        return results;
    }

    /** Sorts a list of expenses in place. */
    public static void sort(List<Expense> list, SortOption option) {

        Comparator<Expense> comparator;

        switch (option) {

            case AMOUNT_HIGH:
                comparator = Comparator.comparingDouble(Expense::getAmount).reversed();
                break;

            case AMOUNT_LOW:
                comparator = Comparator.comparingDouble(Expense::getAmount);
                break;

            case DESCRIPTION:
                comparator = Comparator.comparing(Expense::getDescription,
                                                  String.CASE_INSENSITIVE_ORDER);
                break;

            case NEWEST:
            default:
                comparator = Comparator.comparing(Expense::getDate)
                                       .thenComparing(Expense::getReferenceNo)
                                       .reversed();
                break;
        }

        Collections.sort(list, comparator);
    }

    // ======================================================
    //  TOTALS
    // ======================================================

    public double getTotalExpenses() {

        double total = 0;

        for (Expense expense : records()) {
            total += expense.getAmount();
        }

        return total;
    }

    /** What was spent today (shown under Total Expenses). */
    public double getTodayExpenses() {

        double total = 0;

        for (Expense expense : records()) {

            if (expense.isToday()) {
                total += expense.getAmount();
            }
        }

        return total;
    }

    /** How many expenses are recorded. */
    public int getTotalTransactions() {
        return size();
    }

    // ======================================================
    //  EXPORT
    // ======================================================

    /** Saves every expense to a CSV file that opens in Excel. */
    public void exportToCsv(File file) throws DataStorageException {

        StringBuilder csv = new StringBuilder(
                "Date,Description,Payment Method,Reference No.,Amount,Status\n");

        for (Expense e : records()) {

            csv.append(csvValue(e.getDateText())).append(',')
               .append(csvValue(e.getDescription())).append(',')
               .append(csvValue(e.getPaymentMethod())).append(',')
               .append(csvValue(e.getReferenceNo())).append(',')
               .append(String.format("%.2f", e.getAmount())).append(',')
               .append(csvValue(e.getStatus())).append('\n');
        }

        TextFileStore.writeTextFile(file, csv.toString());
    }

    /** Puts quotes around a CSV value. */
    private static String csvValue(String value) {
        return "\"" + value.replace("\"", "\"\"") + "\"";
    }

    // ======================================================
    //  VALIDATION
    // ======================================================

    /** "250.50" -> 250.5; anything else is explained to the user. */
    public static double parseAmount(String text) throws InvalidInputException {

        if (text == null || text.trim().isEmpty()) {
            throw new InvalidInputException("Amount is required.");
        }

        double amount;

        try {
            amount = Double.parseDouble(text.trim().replace(",", ""));
        } catch (NumberFormatException e) {
            throw new InvalidInputException("Invalid amount. Use numbers only, e.g. 250.50.");
        }

        if (Double.isNaN(amount) || Double.isInfinite(amount)) {
            throw new InvalidInputException("Invalid amount. Use numbers only, e.g. 250.50.");
        }

        if (amount <= 0) {
            throw new InvalidInputException("Amount must be greater than zero.");
        }

        return amount;
    }

    /** Checks the description is filled in. */
    private static String requireDescription(String description) throws InvalidInputException {

        String text = description == null ? "" : description.trim();

        if (text.isEmpty()) {
            throw new InvalidInputException("Expense description is required.");
        }

        return text;
    }

    /** Where the expense with this reference number is (-1 if none). */
    private int indexOf(String referenceNo) {

        List<Expense> expenses = records();

        for (int i = 0; i < expenses.size(); i++) {

            if (expenses.get(i).getReferenceNo().equalsIgnoreCase(referenceNo)) {
                return i;
            }
        }

        return -1;
    }
}
