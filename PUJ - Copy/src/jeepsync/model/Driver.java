package jeepsync.model;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * A jeepney driver. Drivers record trips and expenses, and pick the owner
 * they drive for; that owner's boundary fee is used in their daily report.
 */
public class Driver extends User {

    /** Chosen when the driver's owner does not have a JeepSync account. */
    public static final String OTHER_OWNER = "other";

    private static final List<SystemModule> MODULES =
            Collections.unmodifiableList(Arrays.asList(SystemModule.values()));

    private String ownerUsername;     // "" = no owner chosen yet
    private double otherOwnerFee;     // only used when the owner is OTHER_OWNER

    /** A new driver who has not chosen an owner yet. */
    public Driver(String username, PersonName name, String email,
                  String passwordHash, LocalDate createdAt) {

        this(username, name, email, passwordHash, createdAt,
             "", Owner.DEFAULT_BOUNDARY_FEE);
    }

    /** Overloaded: a driver loaded from the data file. */
    public Driver(String username, PersonName name, String email,
                  String passwordHash, LocalDate createdAt,
                  String ownerUsername, double otherOwnerFee) {

        super(username, name, email, passwordHash, createdAt);

        this.ownerUsername = ownerUsername == null ? "" : ownerUsername;
        this.otherOwnerFee = otherOwnerFee;
    }

    /** Username of the owner this driver works for. */
    public String getOwnerUsername() {
        return ownerUsername;
    }

    /** True when the driver has chosen an owner. */
    public boolean hasOwner() {
        return !ownerUsername.isEmpty();
    }

    /** True when the driver works for an owner who has no account here. */
    public boolean drivesForOtherOwner() {
        return OTHER_OWNER.equals(ownerUsername);
    }

    /** An owner's username, OTHER_OWNER, or "" for none. */
    public void chooseOwner(String ownerUsername) {
        this.ownerUsername = ownerUsername == null ? "" : ownerUsername;
    }

    /** Boundary fee paid to that other owner. */
    public double getOtherOwnerFee() {
        return otherOwnerFee;
    }

    /** Changes the boundary fee paid to the other owner. */
    public void setOtherOwnerFee(double otherOwnerFee) {
        this.otherOwnerFee = otherOwnerFee;
    }

    /** Role name shown in the app. */
    @Override
    public String getRole() {
        return "Driver";
    }

    /** The pages a driver may open. */
    @Override
    public List<SystemModule> getAllowedModules() {
        return MODULES;
    }

    /** Extra values saved for a driver (owner and fee). */
    @Override
    protected String[] getExtraFields() {
        return new String[] { ownerUsername, String.valueOf(otherOwnerFee) };
    }
}
