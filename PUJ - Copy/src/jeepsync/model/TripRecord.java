package jeepsync.model;

import java.time.LocalDateTime;

import jeepsync.data.Storable;

/** One passenger trip: where they rode from and to, their type and the fare paid. */
public class TripRecord implements Storable {

    // shared by all trips (static), so every trip gets its own id
    private static long lastId = System.currentTimeMillis();

    private final long id;
    private final String origin;
    private final String destination;
    private final PassengerType passengerType;
    private final double fare;
    private final double regularFare;
    private final LocalDateTime recordedAt;

    /** A new trip, recorded now. */
    public TripRecord(String origin, String destination, PassengerType passengerType,
                      double fare, double regularFare) {

        this(nextId(), origin, destination, passengerType,
             fare, regularFare, LocalDateTime.now());
    }

    /** Overloaded: a trip loaded from the data file, or an edited trip that keeps its id. */
    public TripRecord(long id, String origin, String destination, PassengerType passengerType,
                      double fare, double regularFare, LocalDateTime recordedAt) {

        this.id = id;
        this.origin = origin;
        this.destination = destination;
        this.passengerType = passengerType;
        this.fare = fare;
        this.regularFare = regularFare;
        this.recordedAt = recordedAt;

        rememberId(id);
    }

    /** A new id that no other trip has. */
    private static synchronized long nextId() {
        return ++lastId;
    }

    // ids loaded from a file must not be given out again
    private static synchronized void rememberId(long id) {

        if (id > lastId) {
            lastId = id;
        }
    }

    /** The trip's id. */
    public long getId() {
        return id;
    }

    /** Where the passenger got on. */
    public String getOrigin() {
        return origin;
    }

    /** Where the passenger got off. */
    public String getDestination() {
        return destination;
    }

    /** Regular, student, senior or PWD. */
    public PassengerType getPassengerType() {
        return passengerType;
    }

    /** The fare paid. */
    public double getFare() {
        return fare;
    }

    /** The fare before any discount. */
    public double getRegularFare() {
        return regularFare;
    }

    /** Regular fare minus the fare paid (only discounted passengers have one). */
    public double getDiscount() {
        return Math.max(0, regularFare - fare);
    }

    /** When the trip was recorded. */
    public LocalDateTime getRecordedAt() {
        return recordedAt;
    }

    /** The values saved in the database row. */
    @Override
    public String[] toFields() {

        return new String[] {
                String.valueOf(id), origin, destination, passengerType.getLabel(),
                String.valueOf(fare), String.valueOf(regularFare), recordedAt.toString()
        };
    }
}
