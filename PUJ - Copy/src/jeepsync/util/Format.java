package jeepsync.util;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * Formats money, dates and counts the same way everywhere,
 * e.g. "PHP 1,234.50" (shown with the peso sign), "November 18, 2026"
 * and "2 jeepneys".
 */
public final class Format {

    private static final DecimalFormat MONEY =
            new DecimalFormat("#,##0.00", DecimalFormatSymbols.getInstance(Locale.US));

    private static final DateTimeFormatter LONG_DATE =
            DateTimeFormatter.ofPattern("MMMM d, yyyy", Locale.ENGLISH);

    // the peso sign when the screen font has it, otherwise "PHP "
    private static String currencySymbol = "\u20B1";

    /** No objects: only static methods. */
    private Format() {
        // only static helpers
    }

    /** Changes the money sign used. */
    public static void setCurrencySymbol(String symbol) {
        currencySymbol = symbol;
    }

    /** 1234.5 -> "[peso]1,234.50", -20 -> "-[peso]20.00" */
    public static String peso(double amount) {
        return (amount < 0 ? "-" : "") + currencySymbol + MONEY.format(Math.abs(amount));
    }

    /** 1234.5 -> "1,234.50" (no currency sign, used in the fare matrix) */
    public static String amount(double amount) {
        return MONEY.format(amount);
    }

    /** 2026-11-18 -> "November 18, 2026" */
    public static String longDate(LocalDate date) {
        return date.format(LONG_DATE);
    }

    /** plural(1, "jeepney") -> "1 jeepney", plural(2, "jeepney") -> "2 jeepneys" */
    public static String plural(int count, String word) {
        return count + " " + word + (count == 1 ? "" : "s");
    }
}
