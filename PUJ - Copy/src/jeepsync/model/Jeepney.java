package jeepsync.model;

/**
 * One jeepney on the route: the driver who chose an owner, paired with that owner.
 * An owner with two drivers has two jeepneys, and sees two reports.
 */
public class Jeepney {

    private final Driver driver;
    private final Owner owner;

    /** A jeepney: its driver and its owner. */
    public Jeepney(Driver driver, Owner owner) {
        this.driver = driver;
        this.owner = owner;
    }

    /** The jeepney's driver. */
    public Driver getDriver() {
        return driver;
    }

    /** The jeepney's owner. */
    public Owner getOwner() {
        return owner;
    }

    /** The route the jeepney runs. */
    public String getRoute() {
        return Route.ROUTE_NAME;
    }
}
