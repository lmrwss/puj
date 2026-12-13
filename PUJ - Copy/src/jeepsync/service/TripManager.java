package jeepsync.service;

import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

import jeepsync.data.Storage;
import jeepsync.data.Table;
import jeepsync.exception.DataStorageException;
import jeepsync.exception.InvalidInputException;
import jeepsync.model.PassengerType;
import jeepsync.model.TripRecord;

/**
 * The trips of one account: add, edit, delete, search, sort and total them.
 *
 * Loading and saving (the "trips" table) come from RecordManager.
 * A guest's TripManager is temporary: nothing is saved.
 */
public class TripManager extends RecordManager<TripRecord> {

    /** Sort orders offered in the Trip Viewer (the first is the starting one). */
    public enum SortOption {

        FROM_MATRIX("From (matrix order)"),   // From, then To, then passenger type
        TO_MATRIX("To (matrix order)"),       // To, then From
        NEWEST("Newest first"),
        OLDEST("Oldest first"),
        FARE_HIGH("Fare: high to low"),
        FARE_LOW("Fare: low to high");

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

    /** Trips saved for an account. */
    public TripManager(String accountUsername, Storage storage) {
        super(accountUsername, storage);
    }

    /** Overloaded: temporary trips (guests), kept in memory only. */
    public TripManager() {
        this(null, null);
    }

    /** The database table for trips. */
    @Override
    protected Table table() {
        return Table.TRIPS;
    }

    /** Turns a saved row back into a TripRecord (null if damaged). */
    @Override
    protected TripRecord parse(String[] f) {

        try {
            return new TripRecord(
                    Long.parseLong(f[0]), f[1], f[2], PassengerType.fromLabel(f[3]),
                    Double.parseDouble(f[4]), Double.parseDouble(f[5]),
                    LocalDateTime.parse(f[6]));

        } catch (IllegalArgumentException | DateTimeParseException
                 | ArrayIndexOutOfBoundsException e) {

            return null;   // damaged line
        }
    }

    // ======================================================
    //  ADD, EDIT, DELETE
    // ======================================================

    /** Records a trip; the fare comes from the fare matrix. */
    public TripRecord addTrip(String origin, String destination, PassengerType type)
            throws InvalidInputException, DataStorageException {

        double fare = RouteData.calculateFare(origin, destination, type);
        double regularFare = RouteData.calculateFare(origin, destination);

        return addRecord(new TripRecord(origin, destination, type, fare, regularFare));
    }

    /** Changes a trip's stops or passenger type; it keeps its id and time. */
    public TripRecord updateTrip(long id, String origin, String destination, PassengerType type)
            throws InvalidInputException, DataStorageException {

        int index = indexOf(id);

        if (index < 0) {
            throw new InvalidInputException("That trip no longer exists.");
        }

        TripRecord updated = new TripRecord(
                id, origin, destination, type,
                RouteData.calculateFare(origin, destination, type),
                RouteData.calculateFare(origin, destination),
                records().get(index).getRecordedAt());

        return replaceRecord(index, updated);
    }

    /** Deletes the trip with this id. */
    public boolean deleteTrip(long id) throws DataStorageException {

        int index = indexOf(id);

        if (index < 0) {
            return false;
        }

        removeRecord(index);

        return true;
    }

    /** Deletes every trip. */
    public void clearTrips() throws DataStorageException {
        removeAllRecords();
    }

    // ======================================================
    //  VIEW, SEARCH, SORT
    // ======================================================

    /** A copy of every trip, in the order they were recorded. */
    public List<TripRecord> getTrips() {
        return copyOfRecords();
    }

    /** The trip with this id, or null. */
    public TripRecord findTrip(long id) {

        int index = indexOf(id);

        return index < 0 ? null : records().get(index);
    }

    /** Trips whose origin or destination contains the text (linear search). */
    public List<TripRecord> search(String text) {
        return search(text, null);
    }

    /** Overloaded: also keep only one passenger type (null = all types). */
    public List<TripRecord> search(String text, PassengerType type) {

        String query = text == null ? "" : text.trim().toLowerCase();
        List<TripRecord> results = new ArrayList<>();

        for (TripRecord trip : records()) {

            boolean textMatches = query.isEmpty()
                    || trip.getOrigin().toLowerCase().contains(query)
                    || trip.getDestination().toLowerCase().contains(query);

            boolean typeMatches = type == null || trip.getPassengerType() == type;

            if (textMatches && typeMatches) {
                results.add(trip);
            }
        }

        return results;
    }

    /** Sorts a list of trips in place. */
    public static void sort(List<TripRecord> list, SortOption option) {

        Comparator<TripRecord> byTime =
                Comparator.comparing(TripRecord::getRecordedAt)
                          .thenComparingLong(TripRecord::getId);

        // fare matrix order, not A-Z: Sabang first, Tanauan last
        // (same as the website's Trip Records)
        Comparator<TripRecord> byFrom =
                Comparator.comparingInt(trip -> RouteData.getStopOrder(trip.getOrigin()));
        Comparator<TripRecord> byTo =
                Comparator.comparingInt(trip -> RouteData.getStopOrder(trip.getDestination()));

        Comparator<TripRecord> comparator;

        switch (option) {

            case FROM_MATRIX:
                // passenger types in the form's order: Regular, Student, Senior Citizen, PWD
                comparator = byFrom.thenComparing(byTo)
                        .thenComparing(TripRecord::getPassengerType)
                        .thenComparing(byTime);
                break;

            case OLDEST:
                comparator = byTime;
                break;

            case FARE_HIGH:
                comparator = Comparator.comparingDouble(TripRecord::getFare).reversed();
                break;

            case FARE_LOW:
                comparator = Comparator.comparingDouble(TripRecord::getFare);
                break;

            case TO_MATRIX:
                comparator = byTo.thenComparing(byFrom).thenComparing(byTime);
                break;

            case NEWEST:
            default:
                comparator = byTime.reversed();
                break;
        }

        Collections.sort(list, comparator);
    }

    // ======================================================
    //  TOTALS
    // ======================================================

    public int getTotalPassengers() {
        return size();
    }

    /** Total of all fares. */
    public double getTotalCollection() {

        double total = 0;

        for (TripRecord trip : records()) {
            total += trip.getFare();
        }

        return total;
    }

    /** Where the trip with this id is (-1 if none). */
    private int indexOf(long id) {

        List<TripRecord> trips = records();

        for (int i = 0; i < trips.size(); i++) {

            if (trips.get(i).getId() == id) {
                return i;
            }
        }

        return -1;
    }
}
