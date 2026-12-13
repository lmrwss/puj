package jeepsync.service;

import java.io.File;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import jeepsync.data.DatabaseStore;
import jeepsync.data.Storage;
import jeepsync.data.Table;
import jeepsync.data.TextFileStore;
import jeepsync.exception.DataStorageException;
import jeepsync.exception.InvalidInputException;
import jeepsync.model.Expense;
import jeepsync.model.FinishedTour;
import jeepsync.model.SavedReport;
import jeepsync.model.TripRecord;
import jeepsync.model.User;

/**
 * The running JeepSync system: where data is stored, every account,
 * the saved daily reports, and who is signed in right now.
 *
 * Everything here is static because there is exactly one system
 * per running program (the constructor is private).
 */
public final class JeepSyncSystem {

    /** Saved data is kept in a "data" folder next to where the program runs. */
    private static final File DATA_FOLDER = new File("data");

    private static final File DATABASE_FILE = new File(DATA_FOLDER, "jeepsync.db");

    private static final List<SavedReport> SAVED_REPORTS = new ArrayList<>();

    /** accounts that finished or skipped the app tour, by lower-case username */
    private static final Map<String, FinishedTour> FINISHED_TOURS = new HashMap<>();

    /** a guest's tour is only remembered until they log out */
    private static boolean guestFinishedTour;

    /** the database, or the text files until start() has chosen */
    private static Storage storage = new TextFileStore(DATA_FOLDER);

    private static UserManager users = new UserManager(storage);

    /** why the text files are used instead of the database, or "" */
    private static String storageNotice = "";

    private static User currentUser;
    private static TripManager tripManager;
    private static ExpenseManager expenseManager;

    /** sends and checks the codes emailed on Create Account and Profile */
    private static EmailCode emailCode = new EmailCode();

    /** No objects: everything here is static. */
    private JeepSyncSystem() {
        // no objects: everything is static
    }

    /**
     * Chooses where data is saved, then loads the accounts and saved reports.
     * Called once when the program starts.
     */
    public static void start() throws DataStorageException {

        storage = chooseStorage();
        users = new UserManager(storage);

        users.load();
        loadSavedReports();
        loadFinishedTours();
    }

    /**
     * The SQLite database when its JDBC driver is available; otherwise the
     * text files, so JeepSync still works. The first time the database is
     * opened, the records already saved in the text files are copied into it.
     */
    private static Storage chooseStorage() {

        TextFileStore files = new TextFileStore(DATA_FOLDER);
        DatabaseStore database = new DatabaseStore(DATABASE_FILE);

        try {
            database.open();

            if (database.isEmpty() && new File(DATA_FOLDER, Table.USERS.fileName(null)).exists()) {
                database.importFrom(files);
            }

            storageNotice = "";

            return database;

        } catch (DataStorageException e) {

            storageNotice = e.getMessage() + " Records are saved in text files instead.";

            return files;
        }
    }

    /** The accounts manager. */
    public static UserManager getUserManager() {
        return users;
    }

    /** The database storage. */
    public static Storage getStorage() {
        return storage;
    }

    /** "Saved in: SQLite database (data/jeepsync.db)" */
    public static String getStorageDescription() {
        return storage.describe();
    }

    /** Why the database is not used, or "" when it is. */
    public static String getStorageNotice() {
        return storageNotice;
    }

    /** The email-code service. */
    public static EmailCode getEmailCode() {
        return emailCode;
    }

    /** Uses another email service (the tests use a pretend one on this computer). */
    public static void setEmailCode(EmailCode code) {
        emailCode = code;
    }

    // ======================================================
    //  SESSION
    // ======================================================

    /**
     * Opens a session for the user and loads their own trips and expenses.
     * Guests get empty, temporary records that are never saved.
     */
    public static void signIn(User user) throws DataStorageException {

        currentUser = user;
        guestFinishedTour = false;   // every guest session gets the tour again

        if (user.isGuest()) {
            tripManager = new TripManager();
            expenseManager = new ExpenseManager();
            return;
        }

        tripManager = new TripManager(user.getUsername(), storage);
        expenseManager = new ExpenseManager(user.getUsername(), storage);

        // load both; if one fails the other still works, then report the problem
        DataStorageException problem = null;

        try {
            tripManager.load();
        } catch (DataStorageException e) {
            problem = e;
        }

        try {
            expenseManager.load();
        } catch (DataStorageException e) {
            problem = e;
        }

        if (problem != null) {
            throw problem;
        }
    }

    /** Ends the session. A guest's temporary records are thrown away. */
    public static void signOut() {
        currentUser = null;
        tripManager = null;
        expenseManager = null;
    }

    /** The signed-in user. */
    public static User getCurrentUser() {
        return currentUser;
    }

    /**
     * Deletes the signed-in account for good, after checking its password,
     * and ends the session.
     *
     * Its trips, expenses and the daily reports it saved go first, so a
     * new account with the same username never finds them. Reports that
     * drivers saved with this owner stay with the drivers, without a link
     * to the deleted account.
     */
    public static void deleteAccount(String password)
            throws InvalidInputException, DataStorageException {

        User user = currentUser;

        users.checkPassword(user, password);

        String username = user.getUsername();

        storage.deleteAll(Table.TRIPS, username);
        storage.deleteAll(Table.EXPENSES, username);

        for (int i = SAVED_REPORTS.size() - 1; i >= 0; i--) {

            SavedReport report = SAVED_REPORTS.get(i);

            if (report.getDriverUsername().equalsIgnoreCase(username)) {

                storage.delete(Table.SAVED_REPORTS, null, report);
                SAVED_REPORTS.remove(i);

            } else if (report.getOwnerUsername().equalsIgnoreCase(username)) {

                SavedReport unlinked = new SavedReport(
                        report.getId(), report.getDate(),
                        report.getDriverUsername(), report.getDriverName(),
                        "", report.getOwnerName(),
                        report.getPassengers(), report.getTotalCollection(),
                        report.getTotalExpenses(), report.getBoundaryFee(),
                        report.getReportText());

                storage.update(Table.SAVED_REPORTS, null, report, unlinked);
                SAVED_REPORTS.set(i, unlinked);
            }
        }

        // a new account with the same username gets the app tour again
        FinishedTour tour = FINISHED_TOURS.remove(tourKey(username));

        if (tour != null) {
            storage.delete(Table.FINISHED_TOURS, null, tour);
        }

        users.removeAccount(user);

        signOut();
    }

    /** The signed-in user's own trips. */
    public static TripManager getTripManager() {
        return tripManager;
    }

    /** The signed-in user's own expenses. */
    public static ExpenseManager getExpenseManager() {
        return expenseManager;
    }

    // ======================================================
    //  ANOTHER ACCOUNT'S RECORDS (owner reading a driver)
    // ======================================================

    public static List<TripRecord> loadTripsOf(String username) throws DataStorageException {

        TripManager manager = new TripManager(username, storage);
        manager.load();

        return manager.getTrips();
    }

    /** Loads one account's expenses. */
    public static List<Expense> loadExpensesOf(String username) throws DataStorageException {

        ExpenseManager manager = new ExpenseManager(username, storage);
        manager.load();

        return manager.getExpenses();
    }

    // ======================================================
    //  SAVED REPORTS (the "saved_reports" table)
    // ======================================================

    /** The shared list of saved reports; ReportViewer decides who sees which. */
    static List<SavedReport> getSavedReportList() {
        return SAVED_REPORTS;
    }

    /** Saves a new report, or replaces the one saved earlier the same day. */
    static void saveReport(SavedReport replaced, SavedReport report) throws DataStorageException {

        if (replaced == null) {
            storage.insert(Table.SAVED_REPORTS, null, report);
        } else {
            storage.update(Table.SAVED_REPORTS, null, replaced, report);
        }
    }

    static void deleteSavedReport(SavedReport report) throws DataStorageException {
        storage.delete(Table.SAVED_REPORTS, null, report);
    }

    // ======================================================
    //  APP TOUR (the "finished_tours" table)
    // ======================================================

    /** true once this account finished or skipped the app tour (a guest: this session only) */
    public static boolean hasFinishedTour(User user) {
        return user.isGuest() ? guestFinishedTour : FINISHED_TOURS.containsKey(tourKey(user.getUsername()));
    }

    /**
     * Remembers that this account finished or skipped the tour, so it
     * doesn't open by itself at the next sign-in. If saving fails, it is
     * still remembered until the program closes.
     */
    public static void finishTour(User user) throws DataStorageException {

        if (user.isGuest()) {
            guestFinishedTour = true;
            return;
        }

        String key = tourKey(user.getUsername());

        if (FINISHED_TOURS.containsKey(key)) {
            return;
        }

        FinishedTour tour = new FinishedTour(user.getUsername(), LocalDate.now());
        FINISHED_TOURS.put(key, tour);

        storage.insert(Table.FINISHED_TOURS, null, tour);
    }

    private static String tourKey(String username) {
        return username.toLowerCase(Locale.ROOT);
    }

    /** Loads who has finished the tour. */
    private static void loadFinishedTours() throws DataStorageException {

        FINISHED_TOURS.clear();

        for (String[] f : storage.readAll(Table.FINISHED_TOURS, null)) {

            try {
                FINISHED_TOURS.put(tourKey(f[0]), new FinishedTour(f[0], LocalDate.parse(f[1])));

            } catch (DateTimeParseException | ArrayIndexOutOfBoundsException e) {

                // skip a damaged row
            }
        }
    }

    /** Loads the saved reports from the database. */
    private static void loadSavedReports() throws DataStorageException {

        SAVED_REPORTS.clear();

        for (String[] f : storage.readAll(Table.SAVED_REPORTS, null)) {

            try {
                SAVED_REPORTS.add(new SavedReport(
                        Long.parseLong(f[0]), LocalDate.parse(f[1]),
                        f[2], f[3], f[4], f[5],
                        Integer.parseInt(f[6]), Double.parseDouble(f[7]),
                        Double.parseDouble(f[8]), Double.parseDouble(f[9]),
                        f[10]));

            } catch (NumberFormatException | DateTimeParseException
                     | ArrayIndexOutOfBoundsException e) {

                // skip a damaged row instead of losing every report
            }
        }
    }
}
