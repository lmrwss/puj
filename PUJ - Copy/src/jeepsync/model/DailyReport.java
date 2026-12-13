package jeepsync.model;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Today's figures for one jeepney (a driver's report),
 * or for all of an owner's jeepneys together (a combined report).
 *
 * Everything is computed once in the constructor:
 *   net collection = total collection - expenses
 *   driver income  = net collection - boundary fee
 *   SETTLED when the driver income is 0 or more.
 */
public class DailyReport {

    private final LocalDate date;
    private final String preparedBy;
    private final String role;
    private final String ownerName;      // "" when no owner is set
    private final List<TripRecord> trips;
    private final List<Expense> expenses;
    private final double boundaryFee;

    // collection per passenger type (HashMap: type -> value)
    private final Map<PassengerType, Integer> passengersByType = new HashMap<>();
    private final Map<PassengerType, Double> collectionByType = new HashMap<>();
    private final Map<PassengerType, Double> discountByType = new HashMap<>();

    private double totalCollection;
    private double totalDiscounts;
    private double totalExpenses;

    // only set for an owner's combined report
    private int jeepneyCount = -1;
    private int settledJeepneys;

    public DailyReport(String preparedBy, String role, String ownerName,
                       List<TripRecord> trips, List<Expense> expenses,
                       double boundaryFee) {

        this.date = LocalDate.now();
        this.preparedBy = preparedBy;
        this.role = role;
        this.ownerName = ownerName == null ? "" : ownerName;
        this.trips = new ArrayList<>(trips);
        this.expenses = new ArrayList<>(expenses);
        this.boundaryFee = boundaryFee;

        computeTotals();
    }

    /** Works out the totals from the report's trips and expenses. */
    private void computeTotals() {

        for (PassengerType type : PassengerType.values()) {
            passengersByType.put(type, 0);
            collectionByType.put(type, 0.0);
            discountByType.put(type, 0.0);
        }

        for (TripRecord trip : trips) {

            PassengerType type = trip.getPassengerType();

            passengersByType.put(type, passengersByType.get(type) + 1);
            collectionByType.put(type, collectionByType.get(type) + trip.getFare());
            discountByType.put(type, discountByType.get(type) + trip.getDiscount());

            totalCollection += trip.getFare();
            totalDiscounts += trip.getDiscount();
        }

        for (Expense expense : expenses) {
            totalExpenses += expense.getAmount();
        }
    }

    // ======================================================
    //  WHO AND WHEN
    // ======================================================

    public LocalDate getDate() {
        return date;
    }

    /** Name of the person who made the report. */
    public String getPreparedBy() {
        return preparedBy;
    }

    /** Role of the person who made the report. */
    public String getRole() {
        return role;
    }

    /** The jeepney owner's name. */
    public String getOwnerName() {
        return ownerName;
    }

    /** The trips in the report. */
    public List<TripRecord> getTrips() {
        return Collections.unmodifiableList(trips);
    }

    /** The expenses in the report. */
    public List<Expense> getExpenses() {
        return Collections.unmodifiableList(expenses);
    }

    // ======================================================
    //  FARE COLLECTION
    // ======================================================

    /** All passengers. */
    public int getPassengers() {
        return trips.size();
    }

    /** Overloaded: passengers of one type. */
    public int getPassengers(PassengerType type) {
        return passengersByType.get(type);
    }

    /** All fares collected. */
    public double getTotalCollection() {
        return totalCollection;
    }

    /** Fares collected from one passenger type. */
    public double getCollection(PassengerType type) {
        return collectionByType.get(type);
    }

    /** Total discount given to discounted passengers. */
    public double getTotalDiscounts() {
        return totalDiscounts;
    }

    /** Discount given to one passenger type. */
    public double getDiscount(PassengerType type) {
        return discountByType.get(type);
    }

    // ======================================================
    //  EXPENSES AND BOUNDARY SETTLEMENT
    // ======================================================

    public double getTotalExpenses() {
        return totalExpenses;
    }

    /** The boundary fee due to the owner. */
    public double getBoundaryFee() {
        return boundaryFee;
    }

    /** Collection minus expenses. */
    public double getNetCollection() {
        return totalCollection - totalExpenses;
    }

    /** What the driver keeps after the boundary fee. */
    public double getDriverIncome() {
        return getNetCollection() - boundaryFee;
    }

    /** True when the net collection covers the boundary fee. */
    public boolean isSettled() {
        return getDriverIncome() >= 0;
    }

    /** How much is missing to pay the boundary fee (0 when settled). */
    public double getAmountShort() {
        return isSettled() ? 0 : -getDriverIncome();
    }

    /** SETTLED or UNSETTLED. */
    public String getStatus() {
        return isSettled() ? "SETTLED" : "UNSETTLED";
    }

    // ======================================================
    //  OWNER'S COMBINED REPORT
    // ======================================================

    public void setJeepneySummary(int jeepneyCount, int settledJeepneys) {
        this.jeepneyCount = jeepneyCount;
        this.settledJeepneys = settledJeepneys;
    }

    /** True when the report covers several jeepneys (owner's report). */
    public boolean isCombinedReport() {
        return jeepneyCount >= 0;
    }

    /** How many jeepneys the report covers. */
    public int getJeepneyCount() {
        return Math.max(0, jeepneyCount);
    }

    /** How many of those jeepneys are settled. */
    public int getSettledJeepneys() {
        return settledJeepneys;
    }
}
