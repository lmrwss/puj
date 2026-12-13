package jeepsync.model;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

import jeepsync.data.Storable;

/**
 * A daily report a driver saved (submitted).
 * It keeps a snapshot of the figures and the full report text, so it can be
 * viewed later even after the day's trips and expenses are cleared.
 */
public class SavedReport implements Storable {

    private final long id;
    private final LocalDate date;
    private final String driverUsername;
    private final String driverName;
    private final String ownerUsername;   // "" when the owner is not in JeepSync
    private final String ownerName;
    private final int passengers;
    private final double totalCollection;
    private final double totalExpenses;
    private final double boundaryFee;
    private final String reportText;

    public SavedReport(long id, LocalDate date,
                       String driverUsername, String driverName,
                       String ownerUsername, String ownerName,
                       int passengers, double totalCollection,
                       double totalExpenses, double boundaryFee,
                       String reportText) {

        this.id = id;
        this.date = date;
        this.driverUsername = driverUsername;
        this.driverName = driverName;
        this.ownerUsername = ownerUsername;
        this.ownerName = ownerName;
        this.passengers = passengers;
        this.totalCollection = totalCollection;
        this.totalExpenses = totalExpenses;
        this.boundaryFee = boundaryFee;
        this.reportText = reportText;
    }

    /** The saved report's id. */
    public long getId() {
        return id;
    }

    /** Day of the report. */
    public LocalDate getDate() {
        return date;
    }

    /** Username of the driver. */
    public String getDriverUsername() {
        return driverUsername;
    }

    /** Name of the driver. */
    public String getDriverName() {
        return driverName;
    }

    /** Username of the owner. */
    public String getOwnerUsername() {
        return ownerUsername;
    }

    /** Name of the owner. */
    public String getOwnerName() {
        return ownerName;
    }

    /** Number of passengers. */
    public int getPassengers() {
        return passengers;
    }

    /** All fares collected. */
    public double getTotalCollection() {
        return totalCollection;
    }

    /** All expenses. */
    public double getTotalExpenses() {
        return totalExpenses;
    }

    /** The boundary fee due to the owner. */
    public double getBoundaryFee() {
        return boundaryFee;
    }

    /** The full text of the report. */
    public String getReportText() {
        return reportText;
    }

    /** What the driver keeps after expenses and the boundary fee. */
    public double getDriverIncome() {
        return totalCollection - totalExpenses - boundaryFee;
    }

    /** True when the boundary fee was covered. */
    public boolean isSettled() {
        return getDriverIncome() >= 0;
    }

    /** SETTLED or UNSETTLED. */
    public String getStatus() {
        return isSettled() ? "SETTLED" : "UNSETTLED";
    }

    /** e.g. JS-20261118-4821 (same style as the website) */
    public String getReference() {

        String digits = String.valueOf(id);

        return "JS-" + date.format(DateTimeFormatter.BASIC_ISO_DATE)
                + "-" + digits.substring(Math.max(0, digits.length() - 4));
    }

    /** The values saved in the database row. */
    @Override
    public String[] toFields() {

        return new String[] {
                String.valueOf(id), date.toString(),
                driverUsername, driverName, ownerUsername, ownerName,
                String.valueOf(passengers), String.valueOf(totalCollection),
                String.valueOf(totalExpenses), String.valueOf(boundaryFee),
                reportText
        };
    }
}
