package jeepsync.model;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * A jeepney owner. Owners set their own daily boundary fee and see the
 * reports of the drivers who chose them (one jeepney per driver).
 */
public class Owner extends User {

    public static final double DEFAULT_BOUNDARY_FEE = 1000.00;

    private static final List<SystemModule> MODULES =
            Collections.unmodifiableList(Arrays.asList(
                    SystemModule.DASHBOARD,
                    SystemModule.FARE_CALCULATOR,
                    SystemModule.REPORT_VIEWER,
                    SystemModule.PROFILE,
                    SystemModule.ABOUT));

    private double boundaryFee;

    /** A new owner with the default boundary fee. */
    public Owner(String username, PersonName name, String email,
                 String passwordHash, LocalDate createdAt) {

        this(username, name, email, passwordHash, createdAt, DEFAULT_BOUNDARY_FEE);
    }

    /** Overloaded: an owner loaded from the data file. */
    public Owner(String username, PersonName name, String email,
                 String passwordHash, LocalDate createdAt, double boundaryFee) {

        super(username, name, email, passwordHash, createdAt);

        this.boundaryFee = boundaryFee;
    }

    /** The fixed amount each of this owner's drivers remits every day. */
    public double getBoundaryFee() {
        return boundaryFee;
    }

    /** Changes the boundary fee drivers pay this owner. */
    public void setBoundaryFee(double boundaryFee) {
        this.boundaryFee = boundaryFee;
    }

    /** Role name shown in the app. */
    @Override
    public String getRole() {
        return "Owner";
    }

    /** The pages an owner may open. */
    @Override
    public List<SystemModule> getAllowedModules() {
        return MODULES;
    }

    /** Extra values saved for an owner (boundary fee). */
    @Override
    protected String[] getExtraFields() {
        return new String[] { String.valueOf(boundaryFee) };
    }
}
