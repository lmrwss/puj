package jeepsync.service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import jeepsync.exception.InvalidInputException;
import jeepsync.model.PassengerType;
import jeepsync.model.Route;

/**
 * The official Tanauan - Lipa fare matrix (same figures as the website).
 *
 * A stop's position is its distance in kilometers from Lipa City, so the
 * fare for any trip is the matrix row for the kilometers between two stops.
 */
public final class RouteData {

    private static final String[] STOPS = {
            "Lipa City", "Sabang", "City Hall", "Marawoy", "Balete Junction",
            "Inosluban School", "Inosluban PKI", "Bugtong", "San Andres",
            "Payapa Burol", "Payapa Labac", "Luta Sur", "Luta Norte",
            "Malvar Poblacion", "San Pioquinto", "Darasa Burol", "Darasa Labac",
            "Tanauan"
    };

    // { regular, senior / student / PWD } for 0 km, 1 km, 2 km, ... 17 km
    private static final double[][] FARES = {
            { 0, 0 },
            { 14.00, 11.25 }, { 14.00, 11.25 }, { 14.00, 11.25 }, { 14.00, 11.25 },
            { 16.00, 12.75 }, { 18.00, 14.50 }, { 20.00, 16.00 }, { 22.00, 17.50 },
            { 24.00, 19.25 }, { 26.00, 20.75 }, { 28.00, 22.50 }, { 30.00, 24.00 },
            { 32.00, 25.50 }, { 34.00, 27.25 }, { 36.00, 28.75 }, { 38.00, 30.50 },
            { 40.00, 32.00 }
    };

    private static final List<Route> LIPA_TO_TANAUAN = buildMatrix(false);
    private static final List<Route> TANAUAN_TO_LIPA = buildMatrix(true);

    /** No objects: only static data and methods. */
    private RouteData() {
        // only static data
    }

    /** Builds every route; reversed makes the way back. */
    private static List<Route> buildMatrix(boolean reversed) {

        List<Route> routes = new ArrayList<>();

        for (int km = 0; km < STOPS.length; km++) {

            String stop = reversed ? STOPS[STOPS.length - 1 - km] : STOPS[km];

            routes.add(new Route(stop, km, FARES[km][0], FARES[km][1]));
        }

        return Collections.unmodifiableList(routes);
    }

    /** The matrix for one direction, from 0 km to 17 km. */
    public static List<Route> getMatrix(boolean fromLipa) {
        return fromLipa ? LIPA_TO_TANAUAN : TANAUAN_TO_LIPA;
    }

    /**
     * Stops a passenger can ride between, for the From / To lists:
     * Sabang to Tanauan in fare matrix order (like the website), the
     * same order as the route and the fare table.
     */
    public static List<String> getStops() {

        List<String> stops = new ArrayList<>();

        // STOPS[0] is Lipa City, the 0 km start of the matrix
        for (int i = 1; i < STOPS.length; i++) {
            stops.add(STOPS[i]);
        }

        return stops;
    }

    /**
     * A stop's place in the fare matrix, for sorting by the route
     * instead of A-Z (Sabang 1 ... Tanauan 17). A stop that isn't
     * in the matrix goes after all of them.
     */
    public static int getStopOrder(String stop) {

        int index = indexOf(stop);

        return index < 0 ? STOPS.length : index;
    }

    /** Kilometers between two stops. */
    public static int getDistance(String origin, String destination) throws InvalidInputException {

        int from = indexOf(origin);
        int to = indexOf(destination);

        if (from < 0) {
            throw new InvalidInputException("Please choose a valid current location.");
        }

        if (to < 0) {
            throw new InvalidInputException("Please choose a valid destination.");
        }

        if (from == to) {
            throw new InvalidInputException("The destination must be different from the current location.");
        }

        return Math.abs(to - from);
    }

    /** The fare a passenger pays between two stops. */
    public static double calculateFare(String origin, String destination, PassengerType type)
            throws InvalidInputException {

        if (type == null) {
            throw new InvalidInputException("Please choose the passenger type.");
        }

        return LIPA_TO_TANAUAN.get(getDistance(origin, destination)).getFare(type);
    }

    /** Overloaded: the regular (undiscounted) fare between two stops. */
    public static double calculateFare(String origin, String destination)
            throws InvalidInputException {

        return calculateFare(origin, destination, PassengerType.REGULAR);
    }

    /** Where a stop is in the list (-1 if none). */
    private static int indexOf(String stop) {

        for (int i = 0; i < STOPS.length; i++) {

            if (STOPS[i].equalsIgnoreCase(stop)) {
                return i;
            }
        }

        return -1;
    }
}
