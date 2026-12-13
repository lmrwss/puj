package jeepsync.model;

import java.time.LocalDate;

import jeepsync.data.Storable;
import jeepsync.util.Format;

/** One operational expense, e.g. diesel, a car wash or a repair. */
public class Expense implements Storable {

    public static final String[] PAYMENT_METHODS = { "Cash", "GCash", "Card" };

    private static final String DEFAULT_PAYMENT = "Cash";
    private static final String DEFAULT_STATUS = "Recorded";

    // shared by every Expense, so each new one gets its own reference number
    private static int nextReferenceNumber = 1;

    private final LocalDate date;
    private final String description;
    private final String paymentMethod;
    private final String referenceNo;
    private final double amount;
    private final String status;

    /** Every detail: used when loading from the data file and when editing. */
    public Expense(LocalDate date, String description, String paymentMethod,
                   String referenceNo, double amount, String status) {

        this.date = date;
        this.description = description;
        this.paymentMethod = paymentMethod;
        this.referenceNo = referenceNo;
        this.amount = amount;
        this.status = status;

        rememberReference(referenceNo);
    }

    /** Overloaded: a new expense from the Add Expense form, dated today. */
    public Expense(String description, String paymentMethod, double amount) {

        this(LocalDate.now(), description, paymentMethod,
             nextReferenceNo(), amount, DEFAULT_STATUS);
    }

    /** Overloaded: a quick entry with only a description and amount. */
    public Expense(String description, double amount) {
        this(description, DEFAULT_PAYMENT, amount);
    }

    /** EXP-0001, EXP-0002, ... */
    private static synchronized String nextReferenceNo() {
        return String.format("EXP-%04d", nextReferenceNumber++);
    }

    // numbers loaded from a file must not be given out again
    private static synchronized void rememberReference(String referenceNo) {

        if (referenceNo == null || !referenceNo.startsWith("EXP-")) {
            return;
        }

        try {
            int number = Integer.parseInt(referenceNo.substring(4));

            if (number >= nextReferenceNumber) {
                nextReferenceNumber = number + 1;
            }

        } catch (NumberFormatException e) {
            // not one of our numbers; nothing to remember
        }
    }

    /** Day of the expense. */
    public LocalDate getDate() {
        return date;
    }

    /** "November 18, 2026" */
    public String getDateText() {
        return Format.longDate(date);
    }

    /** What the money was spent on. */
    public String getDescription() {
        return description;
    }

    /** How it was paid. */
    public String getPaymentMethod() {
        return paymentMethod;
    }

    /** The expense's reference number. */
    public String getReferenceNo() {
        return referenceNo;
    }

    /** How much was spent. */
    public double getAmount() {
        return amount;
    }

    /** The expense's status. */
    public String getStatus() {
        return status;
    }

    /** true when the expense was recorded today */
    public boolean isToday() {
        return LocalDate.now().equals(date);
    }

    /** The values saved in the database row. */
    @Override
    public String[] toFields() {

        return new String[] {
                date.toString(), description, paymentMethod,
                referenceNo, String.valueOf(amount), status
        };
    }
}
