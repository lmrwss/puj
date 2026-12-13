package jeepsync.service;

import java.io.File;

import jeepsync.data.TextFileStore;
import jeepsync.exception.DataStorageException;
import jeepsync.model.DailyReport;
import jeepsync.model.Expense;
import jeepsync.model.PassengerType;
import jeepsync.util.Format;

/**
 * Writes a daily report as plain text (the same layout as the website's
 * downloaded report) and saves it to a file.
 */
public final class ReportGenerator {

    private static final int WIDTH = 41;

    /** No objects: only static methods. */
    private ReportGenerator() {
        // only static helpers
    }

    /** Builds the plain-text daily report. */
    public static String generateTextReport(DailyReport report) {

        String doubleLine = repeat('=', WIDTH);
        String singleLine = repeat('-', WIDTH);
        boolean combined = report.isCombinedReport();

        StringBuilder text = new StringBuilder();

        text.append(doubleLine).append('\n');
        text.append(center("JEEPSYNC DAILY REPORT")).append('\n');
        text.append(center("Tanauan - Lipa Route")).append('\n');
        text.append(doubleLine).append('\n');

        text.append(String.format("%-14s: %s%n", "Report Date", Format.longDate(report.getDate())));
        text.append(String.format("%-14s: %s (%s)%n", "Prepared By", report.getPreparedBy(), report.getRole()));

        if (combined) {
            text.append(String.format("%-14s: %d (%d settled)%n", "Jeepneys",
                    report.getJeepneyCount(), report.getSettledJeepneys()));
        } else if (!report.getOwnerName().isEmpty()) {
            text.append(String.format("%-14s: %s%n", "Owner", report.getOwnerName()));
        }

        text.append('\n');

        // ---------- FARE COLLECTION ----------

        text.append("FARE COLLECTION\n").append(singleLine).append('\n');

        for (PassengerType type : PassengerType.values()) {
            text.append(String.format("%-16s%5d pax  PHP %10.2f%n",
                    type.getLabel(), report.getPassengers(type), report.getCollection(type)));
        }

        text.append(singleLine).append('\n');
        text.append(countRow("Total Passengers", report.getPassengers()));
        text.append(moneyRow("Total Collection", report.getTotalCollection()));
        text.append(moneyRow("Discounts Granted", report.getTotalDiscounts()));
        text.append('\n');

        // ---------- OPERATIONAL EXPENSES ----------

        text.append("OPERATIONAL EXPENSES\n").append(singleLine).append('\n');

        if (report.getExpenses().isEmpty()) {
            text.append("No expenses recorded.\n");
        } else {
            for (Expense expense : report.getExpenses()) {
                text.append(moneyRow(shorten(expense.getDescription()), expense.getAmount()));
            }
        }

        text.append(singleLine).append('\n');
        text.append(moneyRow("Total Expenses", report.getTotalExpenses()));
        text.append('\n');

        // ---------- BOUNDARY SETTLEMENT ----------

        text.append("BOUNDARY SETTLEMENT\n").append(singleLine).append('\n');
        text.append(moneyRow("Total Collection", report.getTotalCollection()));
        text.append(moneyRow("Less: Expenses", report.getTotalExpenses()));
        text.append(moneyRow("Net Collection", report.getNetCollection()));
        text.append(moneyRow(combined ? "Less: Boundary Fees" : "Less: Boundary Fee (Owner)",
                             report.getBoundaryFee()));
        text.append(singleLine).append('\n');
        text.append(moneyRow(combined ? "Drivers' Income" : "Driver Income", report.getDriverIncome()));

        if (!report.isSettled()) {
            text.append(moneyRow("Amount Short", report.getAmountShort()));
        }

        text.append(textRow("Settlement Status", report.getStatus()));
        text.append(doubleLine);

        return text.toString();
    }

    /** Saves report text to a .txt file the user chose. */
    public static void exportToFile(String reportText, File file) throws DataStorageException {
        TextFileStore.writeTextFile(file, reportText);
    }

    // ======================================================
    //  FORMAT HELPERS
    // ======================================================

    private static String repeat(char character, int times) {

        StringBuilder builder = new StringBuilder();

        for (int i = 0; i < times; i++) {
            builder.append(character);
        }

        return builder.toString();
    }

    /** Centers text on the report's width. */
    private static String center(String text) {
        return repeat(' ', Math.max(0, (WIDTH - text.length()) / 2)) + text;
    }

    /** Cuts text that is too long for a row. */
    private static String shorten(String text) {
        return text.length() > 26 ? text.substring(0, 23) + "..." : text;
    }

    /** A row with a label and a peso amount. */
    private static String moneyRow(String label, double amount) {
        return String.format("%-27sPHP %10.2f%n", label, amount);
    }

    /** A row with a label and a count. */
    private static String countRow(String label, int count) {
        return String.format("%-27s%14d%n", label, count);
    }

    /** A row with a label and a text value. */
    private static String textRow(String label, String value) {
        return String.format("%-27s%14s%n", label, value);
    }
}
