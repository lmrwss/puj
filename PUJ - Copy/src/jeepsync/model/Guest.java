package jeepsync.model;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Someone who chose "Continue as Guest".
 *
 * Guests can try every module, but nothing they enter is saved:
 * a new Guest object (with empty records) is made for every guest session.
 */
public class Guest extends User {

    private static final List<SystemModule> MODULES =
            Collections.unmodifiableList(Arrays.asList(SystemModule.values()));

    // temporary, like the rest of the guest's records
    private double boundaryFee = Owner.DEFAULT_BOUNDARY_FEE;

    /** A guest: no saved account. */
    public Guest() {
        super("Guest", new PersonName("User", "Guest", ""), "", "", LocalDate.now());
    }

    /** Boundary fee used in the guest's reports. */
    public double getBoundaryFee() {
        return boundaryFee;
    }

    /** Changes the guest's boundary fee. */
    public void setBoundaryFee(double boundaryFee) {
        this.boundaryFee = boundaryFee;
    }

    /** Role name shown in the app. */
    @Override
    public String getRole() {
        return "Guest";
    }

    /** The pages a guest may open. */
    @Override
    public List<SystemModule> getAllowedModules() {
        return MODULES;
    }

    /** Always true for a guest. */
    @Override
    public boolean isGuest() {
        return true;
    }

    /** Guests are never saved, so this is not allowed. */
    @Override
    public String[] toFields() {
        throw new UnsupportedOperationException("Guest accounts are never saved.");
    }
}
