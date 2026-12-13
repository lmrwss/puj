package jeepsync.model;

/**
 * One row of the Tanauan - Lipa fare matrix:
 * a stop, its distance in kilometers, and the fares for that distance.
 */
public class Route {

    public static final String ROUTE_NAME = "Tanauan - Lipa";

    private final String destination;
    private final int kilometer;
    private final double regularFare;
    private final double discountedFare;

    public Route(String destination, int kilometer,
                 double regularFare, double discountedFare) {

        this.destination = destination;
        this.kilometer = kilometer;
        this.regularFare = regularFare;
        this.discountedFare = discountedFare;
    }

    /** The stop this route goes to. */
    public String getDestination() {
        return destination;
    }

    /** Distance in kilometres. */
    public int getKilometer() {
        return kilometer;
    }

    /** Fare for regular passengers. */
    public double getRegularFare() {
        return regularFare;
    }

    /** Fare for discounted passengers. */
    public double getDiscountedFare() {
        return discountedFare;
    }

    /** The fare a passenger of this type pays for this distance. */
    public double getFare(PassengerType type) {
        return type.isDiscounted() ? discountedFare : regularFare;
    }

    /** The starting terminal (0 km) has no fare. */
    public boolean hasFare() {
        return kilometer > 0;
    }
}
