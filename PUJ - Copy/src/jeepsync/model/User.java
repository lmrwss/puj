package jeepsync.model;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;

import jeepsync.data.Storable;

/**
 * A JeepSync account.
 *
 * Abstraction  : User is abstract; every real user is a Commuter,
 *                Driver, Owner or Guest.
 * Polymorphism : each subclass answers getRole() and getAllowedModules()
 *                in its own way, so the sidebar and page access follow
 *                the role without checking the class by hand.
 * Encapsulation: the fields are private; other classes use the getters.
 */
public abstract class User implements Storable {

    private final String username;
    private PersonName name;
    private String email;
    private String passwordHash;
    private final LocalDate createdAt;

    protected User(String username, PersonName name, String email,
                   String passwordHash, LocalDate createdAt) {

        this.username = username;
        this.name = name;
        this.email = email;
        this.passwordHash = passwordHash;
        this.createdAt = createdAt;
    }

    // ======================================================
    //  ROLE (each subclass decides)
    // ======================================================

    /** "Commuter", "Driver", "Owner" or "Guest". */
    public abstract String getRole();

    /** The modules shown in this user's sidebar, in order. */
    public abstract List<SystemModule> getAllowedModules();

    /** True when this user may open the page. */
    public boolean canAccess(SystemModule module) {
        return getAllowedModules().contains(module);
    }

    /** Guests are never saved, and their records are temporary. */
    public boolean isGuest() {
        return false;
    }

    // ======================================================
    //  ACCOUNT DETAILS
    // ======================================================

    public String getUsername() {
        return username;
    }

    /** Last name, first name and middle initial. */
    public PersonName getName() {
        return name;
    }

    /** Changes the user's name. */
    public void setName(PersonName name) {
        this.name = name;
    }

    /** "Juan D. Dela Cruz", built from the name's parts. */
    public String getFullName() {
        return name.getFullName();
    }

    /** The user's email. */
    public String getEmail() {
        return email;
    }

    /** Changes the user's email. */
    public void setEmail(String email) {
        this.email = email;
    }

    /** The saved hash of the password (never the password itself). */
    public String getPasswordHash() {
        return passwordHash;
    }

    /** Changes the saved password hash. */
    public void setPasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    /** Day the account was made. */
    public LocalDate getCreatedAt() {
        return createdAt;
    }

    /** "Juan Dela Cruz" -> "JC" (shown in the round avatar). */
    public String getInitials() {

        String[] parts = getFullName().trim().split("\\s+");

        if (parts.length == 0 || parts[0].isEmpty()) {
            return "?";
        }

        String initials = parts[0].substring(0, 1);

        if (parts.length > 1) {
            initials += parts[parts.length - 1].substring(0, 1);
        }

        return initials.toUpperCase();
    }

    // ======================================================
    //  SAVING
    // ======================================================

    /** Extra values a subclass saves after the common ones (Driver and Owner add some). */
    protected String[] getExtraFields() {
        return new String[0];
    }

    /**
     * The values saved in the database row: the common ones, the role's
     * extra ones, then the three parts of the name (see Table.USERS).
     */
    @Override
    public String[] toFields() {

        String[] common = {
                getRole(), username, getFullName(), email, passwordHash, createdAt.toString()
        };

        String[] extra = getExtraFields();

        String[] nameParts = {
                name.getLastName(), name.getFirstName(), name.getMiddleInitial()
        };

        String[] all = Arrays.copyOf(common, common.length + extra.length + nameParts.length);

        System.arraycopy(extra, 0, all, common.length, extra.length);
        System.arraycopy(nameParts, 0, all, common.length + extra.length, nameParts.length);

        return all;
    }

    /** "Juan Dela Cruz (@juan)" */
    @Override
    public String toString() {
        return getFullName() + " (@" + username + ")";
    }
}
