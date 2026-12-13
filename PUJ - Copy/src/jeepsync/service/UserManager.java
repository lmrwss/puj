package jeepsync.service;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import jeepsync.data.Storage;
import jeepsync.data.Table;
import jeepsync.exception.AccessDeniedException;
import jeepsync.exception.AuthenticationException;
import jeepsync.exception.DataStorageException;
import jeepsync.exception.InvalidInputException;
import jeepsync.model.Commuter;
import jeepsync.model.Driver;
import jeepsync.model.Owner;
import jeepsync.model.PersonName;
import jeepsync.model.User;
import jeepsync.util.PasswordUtil;

/**
 * Creates, signs in and updates accounts, and saves them in the "users"
 * table (or data/users.txt when the database cannot be used).
 *
 * Accounts are kept in an ArrayList (in sign-up order) and in a HashMap
 * (username -> account) for fast lookup when signing in.
 */
public class UserManager {

    public static final String[] ROLES = { "Commuter", "Driver", "Owner" };

    private static final String EMAIL_PATTERN = "^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$";
    private static final String USERNAME_PATTERN = "^[A-Za-z0-9_]{3,20}$";

    /** One account per email address (same message as the website). */
    public static final String EMAIL_TAKEN = "This email address already has an account.";

    private final Storage storage;
    private final List<User> users = new ArrayList<>();
    private final Map<String, User> usersByUsername = new HashMap<>();

    /** Loads the accounts from storage. */
    public UserManager(Storage storage) {
        this.storage = storage;
    }

    // ======================================================
    //  LOADING AND SAVING
    // ======================================================

    public void load() throws DataStorageException {

        users.clear();
        usersByUsername.clear();

        for (String[] fields : storage.readAll(Table.USERS, null)) {

            User user = createUser(fields);

            if (user != null) {
                remember(user);
            }
        }
    }

    /** Saves the changes made to one account (UPDATE in the database). */
    public void saveChanges(User user) throws DataStorageException {
        storage.update(Table.USERS, null, user, user);
    }

    /** Turns a saved line back into the right kind of User. */
    private static User createUser(String[] f) {

        if (f.length < 6) {
            return null;   // damaged line: skip it
        }

        LocalDate createdAt;

        try {
            createdAt = LocalDate.parse(f[5]);
        } catch (DateTimeParseException e) {
            createdAt = LocalDate.now();
        }

        // the name's parts come after the role's extra fields (see Table.USERS)
        PersonName name = savedName(f, 6 + Table.extraFields(f[0]));

        switch (f[0]) {

            case "Commuter":
                return new Commuter(f[1], name, f[3], f[4], createdAt);

            case "Driver":
                return new Driver(f[1], name, f[3], f[4], createdAt,
                        field(f, 6), parseAmount(field(f, 7), Owner.DEFAULT_BOUNDARY_FEE));

            case "Owner":
                return new Owner(f[1], name, f[3], f[4], createdAt,
                        parseAmount(field(f, 6), Owner.DEFAULT_BOUNDARY_FEE));

            default:
                return null;   // unknown role: skip it
        }
    }

    /**
     * Last name, first name and middle initial, saved from this position on.
     * An account saved before the name had three parts has only its full
     * name (field 2): it is split instead.
     */
    private static PersonName savedName(String[] f, int at) {

        PersonName name = new PersonName(field(f, at), field(f, at + 1), field(f, at + 2));

        if (name.getLastName().isEmpty() && name.getFirstName().isEmpty()) {
            return PersonName.fromFullName(f[2]);
        }

        return name;
    }

    /** The value at this position, or empty if missing. */
    private static String field(String[] fields, int index) {
        return index < fields.length ? fields[index] : "";
    }

    /** A number from text, or the fallback if it is not one. */
    private static double parseAmount(String text, double fallback) {

        try {
            return Double.parseDouble(text);
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    /** Adds the user to the lists in memory. */
    private void remember(User user) {
        users.add(user);
        usersByUsername.put(user.getUsername().toLowerCase(), user);
    }

    /** Removes the user from the lists in memory. */
    private void forget(User user) {
        users.remove(user);
        usersByUsername.remove(user.getUsername().toLowerCase());
    }

    // ======================================================
    //  CREATE ACCOUNT AND SIGN IN
    // ======================================================

    /**
     * Creates the account. Create Account first calls checkNewAccount(...),
     * then emails a code to the address (EmailCode), and calls this after
     * the right code is typed.
     */
    public User register(PersonName name, String email, String username,
                         String password, String confirmPassword, String role)
            throws InvalidInputException, DataStorageException {

        checkNewAccount(name, email, username, password, confirmPassword, role);

        String mail = clean(email);
        String user = clean(username);

        String hash = PasswordUtil.hash(password);
        LocalDate today = LocalDate.now();
        User account;

        if ("Commuter".equals(role)) {
            account = new Commuter(user, name, mail, hash, today);
        } else if ("Driver".equals(role)) {
            account = new Driver(user, name, mail, hash, today);
        } else {
            account = new Owner(user, name, mail, hash, today);
        }

        remember(account);

        try {
            storage.insert(Table.USERS, null, account);
        } catch (DataStorageException e) {
            forget(account);   // not saved, so it does not exist
            throw e;
        }

        return account;
    }

    /** Everything Create Account checks, without saving anything. */
    public void checkNewAccount(PersonName name, String email, String username,
                                String password, String confirmPassword, String role)
            throws InvalidInputException {

        String mail = clean(email);
        String user = clean(username);

        validateName(name);
        validateEmail(mail);

        if (findUserByEmail(mail) != null) {
            throw new InvalidInputException(EMAIL_TAKEN);
        }

        // a misspelled provider, or a Gmail address that breaks Gmail's rules
        EmailCheck emailCheck = EmailCheck.of(mail, this);

        if (emailCheck.getStatus() == EmailCheck.Status.TYPO) {
            throw new InvalidInputException("Did you mean " + emailCheck.getDetail() + "?");
        }

        if (emailCheck.getStatus() == EmailCheck.Status.GMAIL_RULES) {
            throw new InvalidInputException(emailCheck.getDetail());
        }

        if (!user.matches(USERNAME_PATTERN)) {
            throw new InvalidInputException(
                    "Usernames are 3 to 20 letters, numbers or underscores (no spaces).");
        }

        if (user.equalsIgnoreCase("Guest") || findUser(user) != null) {
            throw new InvalidInputException("Username already exists.");
        }

        PasswordUtil.validate(password);

        if (!password.equals(confirmPassword)) {
            throw new InvalidInputException("Passwords do not match.");
        }

        if (!Arrays.asList(ROLES).contains(role)) {
            throw new InvalidInputException("Please select your role.");
        }
    }

    /** Checks the username and password and gives back the user. */
    public User login(String username, String password) throws AuthenticationException {

        User user = findUser(clean(username));

        if (user == null) {
            throw new AuthenticationException("Username does not exist.");
        }

        if (!user.getPasswordHash().equals(PasswordUtil.hash(password))) {
            throw new AuthenticationException("Incorrect password.");
        }

        return user;
    }

    // ======================================================
    //  PROFILE
    // ======================================================

    /**
     * Saves a new name and email. When the email changes, the Profile page
     * first calls checkProfile(...), emails a code to the new address, and
     * calls this after the right code is typed.
     */
    public void updateProfile(User user, PersonName name, String email)
            throws InvalidInputException, DataStorageException {

        checkProfile(user, name, email);

        String mail = clean(email);

        PersonName oldName = user.getName();
        String oldEmail = user.getEmail();

        user.setName(name);
        user.setEmail(mail);

        try {
            saveChanges(user);
        } catch (DataStorageException e) {
            user.setName(oldName);
            user.setEmail(oldEmail);
            throw e;
        }
    }

    /** Everything Edit Profile checks, without saving anything. */
    public void checkProfile(User user, PersonName name, String email) throws InvalidInputException {

        requireAccount(user);

        String mail = clean(email);

        validateName(name);
        validateEmail(mail);

        User owner = findUserByEmail(mail);

        if (owner != null && owner != user) {
            throw new InvalidInputException("Another account already uses this email address.");
        }
    }

    /** True when the email is not the account's email now (capitals and spaces ignored). */
    public static boolean isNewEmail(User user, String email) {
        return !clean(email).equalsIgnoreCase(clean(user.getEmail()));
    }

    /** Checks the current password, then saves the new one. */
    public void changePassword(User user, String currentPassword,
                               String newPassword, String confirmPassword)
            throws InvalidInputException, DataStorageException {

        requireAccount(user);

        if (!user.getPasswordHash().equals(PasswordUtil.hash(currentPassword))) {
            throw new InvalidInputException("Incorrect current password.");
        }

        PasswordUtil.validate(newPassword);

        if (newPassword.equals(currentPassword)) {
            throw new InvalidInputException("New password must be different from the current one.");
        }

        if (!newPassword.equals(confirmPassword)) {
            throw new InvalidInputException("Passwords do not match.");
        }

        String oldHash = user.getPasswordHash();

        user.setPasswordHash(PasswordUtil.hash(newPassword));

        try {
            saveChanges(user);
        } catch (DataStorageException e) {
            user.setPasswordHash(oldHash);
            throw e;
        }
    }

    // ======================================================
    //  DELETE ACCOUNT
    // ======================================================

    /** Asks for the account's password before it is deleted. */
    public void checkPassword(User user, String password) throws InvalidInputException {

        requireAccount(user);

        if (password == null || password.isEmpty()) {
            throw new InvalidInputException("Enter your password to delete your account.");
        }

        if (!user.getPasswordHash().equals(PasswordUtil.hash(password))) {
            throw new InvalidInputException("Incorrect password.");
        }
    }

    /**
     * Removes the account itself (DELETE in the database). Drivers who
     * chose this owner go back to having no owner.
     * Its trips, expenses and reports are removed first (JeepSyncSystem).
     */
    void removeAccount(User user) throws DataStorageException {

        requireAccount(user);

        if (user instanceof Owner) {

            for (Driver driver : getDriversOf((Owner) user)) {
                driver.chooseOwner("");
                saveChanges(driver);
            }
        }

        storage.delete(Table.USERS, null, user);
        forget(user);
    }

    // ======================================================
    //  LOOKUPS
    // ======================================================

    public User findUser(String username) {
        return username == null ? null : usersByUsername.get(username.toLowerCase());
    }

    /** The account that uses this email address (capitals and spaces ignored), or null. */
    public User findUserByEmail(String email) {

        String wanted = clean(email);

        if (wanted.isEmpty()) {
            return null;
        }

        for (User user : users) {

            if (wanted.equalsIgnoreCase(clean(user.getEmail()))) {
                return user;
            }
        }

        return null;
    }

    /** The owner with this username, or null. */
    public Owner findOwner(String username) {

        User user = findUser(username);

        return user instanceof Owner ? (Owner) user : null;
    }

    /** Every owner account. */
    public List<Owner> getOwners() {

        List<Owner> owners = new ArrayList<>();

        for (User user : users) {

            if (user instanceof Owner) {
                owners.add((Owner) user);
            }
        }

        owners.sort(Comparator.comparing(User::getFullName, String.CASE_INSENSITIVE_ORDER));

        return owners;
    }

    /** Drivers who chose this owner (one jeepney each). */
    public List<Driver> getDriversOf(Owner owner) {

        List<Driver> drivers = new ArrayList<>();

        for (User user : users) {

            if (user instanceof Driver
                    && ((Driver) user).getOwnerUsername().equalsIgnoreCase(owner.getUsername())) {

                drivers.add((Driver) user);
            }
        }

        drivers.sort(Comparator.comparing(User::getFullName, String.CASE_INSENSITIVE_ORDER));

        return drivers;
    }

    // ======================================================
    //  VALIDATION
    // ======================================================

    private static void validateName(PersonName name) throws InvalidInputException {

        if (name == null || name.getLastName().isEmpty()) {
            throw new InvalidInputException("Please enter your last name.");
        }

        if (name.getFirstName().isEmpty()) {
            throw new InvalidInputException("Please enter your first name.");
        }

        // the middle initial is optional
        if (!name.hasValidMiddleInitial()) {
            throw new InvalidInputException(PersonName.MIDDLE_INITIAL_ERROR);
        }
    }

    /** Checks the email looks valid. */
    private static void validateEmail(String email) throws InvalidInputException {

        if (email.isEmpty()) {
            throw new InvalidInputException("Please enter your email address.");
        }

        if (!email.matches(EMAIL_PATTERN)) {
            throw new InvalidInputException("Enter a valid email address.");
        }
    }

    /** Stops guests from changing an account. */
    private static void requireAccount(User user) {

        if (user == null || user.isGuest()) {
            throw new AccessDeniedException("Guests do not have an account to change.");
        }
    }

    /** Trimmed text (empty for null). */
    private static String clean(String text) {
        return text == null ? "" : text.trim();
    }
}
