package jeepsync.service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import jeepsync.exception.AccessDeniedException;
import jeepsync.exception.DataStorageException;
import jeepsync.exception.InvalidInputException;
import jeepsync.model.DailyReport;
import jeepsync.model.Driver;
import jeepsync.model.Expense;
import jeepsync.model.Guest;
import jeepsync.model.Jeepney;
import jeepsync.model.Owner;
import jeepsync.model.SavedReport;
import jeepsync.model.SystemModule;
import jeepsync.model.TripRecord;
import jeepsync.model.User;

/**
 * Report Viewer module: daily fare collection, operational expenses and the
 * fixed daily boundary settlement between a driver and the jeepney owner.
 *
 * What each role can do:
 *   Owner    : sets their own boundary fee; sees one report per jeepney
 *              (each driver who chose them) plus all jeepneys together;
 *              views and deletes the reports their drivers saved
 *   Driver   : picks the owner they drive for (the boundary fee follows that
 *              owner); views, saves and deletes their own daily reports
 *   Guest    : sees a report of their own temporary records; can try any
 *              boundary fee; cannot save reports
 *   Commuter : cannot open the Report Viewer
 */
public class ReportViewer {

    private final User viewer;

    /** The reports as seen by this user. */
    public ReportViewer(User viewer) {

        if (!canAccess(viewer)) {
            throw new AccessDeniedException(
                    "Access denied: only Drivers, Owners and Guests can open the Report Viewer.");
        }

        this.viewer = viewer;
    }

    /** Driver, Owner and Guest can open the Report Viewer; Commuter cannot. */
    public static boolean canAccess(User user) {
        return user != null && user.canAccess(SystemModule.REPORT_VIEWER);
    }

    /** The user looking at the reports. */
    public User getViewer() {
        return viewer;
    }

    /** True when the viewer is an owner. */
    public boolean isOwner() {
        return viewer instanceof Owner;
    }

    /** True when the viewer is a driver. */
    public boolean isDriver() {
        return viewer instanceof Driver;
    }

    /** The accounts manager. */
    private static UserManager users() {
        return JeepSyncSystem.getUserManager();
    }

    // ======================================================
    //  BOUNDARY FEE
    // ======================================================

    /** The fee per jeepney for this viewer. */
    public double getBoundaryFee() {

        if (viewer instanceof Owner) {
            return ((Owner) viewer).getBoundaryFee();
        }

        if (viewer instanceof Guest) {
            return ((Guest) viewer).getBoundaryFee();
        }

        Driver driver = (Driver) viewer;

        if (driver.drivesForOtherOwner()) {
            return driver.getOtherOwnerFee();
        }

        Owner owner = users().findOwner(driver.getOwnerUsername());

        return owner != null ? owner.getBoundaryFee() : Owner.DEFAULT_BOUNDARY_FEE;
    }

    /**
     * Owners set their own fee, guests can try any fee, and a driver may type
     * the fee only when their owner is not in JeepSync.
     */
    public boolean canChangeBoundaryFee() {

        return viewer instanceof Owner
                || viewer instanceof Guest
                || (viewer instanceof Driver && ((Driver) viewer).drivesForOtherOwner());
    }

    /** Checks and saves a new boundary fee. */
    public void setBoundaryFee(String feeText) throws InvalidInputException, DataStorageException {

        if (!canChangeBoundaryFee()) {
            throw new AccessDeniedException("Only the jeepney owner sets this boundary fee.");
        }

        double fee = parseFee(feeText);

        if (viewer instanceof Guest) {
            ((Guest) viewer).setBoundaryFee(fee);   // temporary, never saved
            return;
        }

        if (viewer instanceof Owner) {

            Owner owner = (Owner) viewer;
            double oldFee = owner.getBoundaryFee();

            owner.setBoundaryFee(fee);

            try {
                users().saveChanges(owner);
            } catch (DataStorageException e) {
                owner.setBoundaryFee(oldFee);
                throw e;
            }

            return;
        }

        Driver driver = (Driver) viewer;
        double oldFee = driver.getOtherOwnerFee();

        driver.setOtherOwnerFee(fee);

        try {
            users().saveChanges(driver);
        } catch (DataStorageException e) {
            driver.setOtherOwnerFee(oldFee);
            throw e;
        }
    }

    /** "1,200.50" -> 1200.5; 0 is allowed, negative amounts are not. */
    public static double parseFee(String text) throws InvalidInputException {

        if (text == null || text.trim().isEmpty()) {
            throw new InvalidInputException("Please enter the boundary fee.");
        }

        double fee;

        try {
            fee = Double.parseDouble(text.trim().replace(",", ""));
        } catch (NumberFormatException e) {
            throw new InvalidInputException("Please enter a valid boundary fee (numbers only).");
        }

        if (Double.isNaN(fee) || Double.isInfinite(fee) || fee < 0) {
            throw new InvalidInputException("Please enter a valid boundary fee (0 or more).");
        }

        return fee;
    }

    // ======================================================
    //  DRIVER'S OWNER
    // ======================================================

    /** The registered owner this driver chose, or null. */
    public Owner getDriverOwner() {

        if (!(viewer instanceof Driver)) {
            return null;
        }

        return users().findOwner(((Driver) viewer).getOwnerUsername());
    }

    /** Who the boundary is paid to, for the report ("" when nobody is set). */
    public String getOwnerName() {

        if (viewer instanceof Owner) {
            return viewer.getFullName();
        }

        if (!(viewer instanceof Driver)) {
            return "";
        }

        if (((Driver) viewer).drivesForOtherOwner()) {
            return "Other owner (not in JeepSync)";
        }

        Owner owner = getDriverOwner();

        return owner == null ? "" : owner.getFullName();
    }

    /** A registered owner's username, Driver.OTHER_OWNER, or "" for none. */
    public void chooseOwner(String ownerUsername) throws DataStorageException {

        if (!(viewer instanceof Driver)) {
            throw new AccessDeniedException("Only drivers choose a jeepney owner.");
        }

        Driver driver = (Driver) viewer;
        String oldOwner = driver.getOwnerUsername();
        double oldFee = driver.getOtherOwnerFee();

        // switching to "Other owner" starts from the fee in use now
        if (Driver.OTHER_OWNER.equals(ownerUsername) && !driver.drivesForOtherOwner()) {
            driver.setOtherOwnerFee(getBoundaryFee());
        }

        driver.chooseOwner(ownerUsername);

        try {
            users().saveChanges(driver);
        } catch (DataStorageException e) {
            driver.chooseOwner(oldOwner);
            driver.setOtherOwnerFee(oldFee);
            throw e;
        }
    }

    // ======================================================
    //  JEEPNEYS (OWNER)
    // ======================================================

    /** One jeepney for each driver who chose this owner. */
    public List<Jeepney> getJeepneys() {

        List<Jeepney> jeepneys = new ArrayList<>();

        if (viewer instanceof Owner) {

            Owner owner = (Owner) viewer;

            for (Driver driver : users().getDriversOf(owner)) {
                jeepneys.add(new Jeepney(driver, owner));
            }
        }

        return jeepneys;
    }

    // ======================================================
    //  TODAY'S REPORT
    // ======================================================

    /**
     * Driver / guest: their own trips and expenses.
     * Owner: all of their jeepneys together.
     */
    public DailyReport buildTodayReport() throws DataStorageException {

        if (viewer instanceof Owner) {
            return buildOwnerReport((Owner) viewer);
        }

        return new DailyReport(
                viewer.getFullName(), viewer.getRole(), getOwnerName(),
                JeepSyncSystem.getTripManager().getTrips(),
                JeepSyncSystem.getExpenseManager().getExpenses(),
                getBoundaryFee());
    }

    /** One jeepney's report, as its owner sees it. */
    public DailyReport buildJeepneyReport(Jeepney jeepney) throws DataStorageException {

        Driver driver = jeepney.getDriver();
        Owner owner = jeepney.getOwner();

        return new DailyReport(
                driver.getFullName(), driver.getRole(), owner.getFullName(),
                JeepSyncSystem.loadTripsOf(driver.getUsername()),
                JeepSyncSystem.loadExpensesOf(driver.getUsername()),
                owner.getBoundaryFee());
    }

    /** The combined report of all the owner's jeepneys. */
    private DailyReport buildOwnerReport(Owner owner) throws DataStorageException {

        List<Jeepney> jeepneys = getJeepneys();
        List<TripRecord> allTrips = new ArrayList<>();
        List<Expense> allExpenses = new ArrayList<>();
        int settled = 0;

        for (Jeepney jeepney : jeepneys) {

            DailyReport report = buildJeepneyReport(jeepney);
            String driverName = jeepney.getDriver().getFullName();

            allTrips.addAll(report.getTrips());

            // each expense shows whose jeepney it was for
            for (Expense e : report.getExpenses()) {
                allExpenses.add(new Expense(e.getDate(), e.getDescription() + " (" + driverName + ")",
                        e.getPaymentMethod(), e.getReferenceNo(),
                        e.getAmount(), e.getStatus()));
            }

            if (report.isSettled()) {
                settled++;
            }
        }

        DailyReport combined = new DailyReport(
                owner.getFullName(), owner.getRole(), owner.getFullName(),
                allTrips, allExpenses, owner.getBoundaryFee() * jeepneys.size());

        combined.setJeepneySummary(jeepneys.size(), settled);

        return combined;
    }

    // ======================================================
    //  SAVED REPORTS
    // ======================================================

    public boolean hasSavedReportToday() {

        for (SavedReport report : getSavedReports()) {

            if (report.getDate().equals(LocalDate.now())) {
                return true;
            }
        }

        return false;
    }

    /** Driver submits today's report; a second save on the same day replaces the first. */
    public SavedReport saveTodayReport() throws DataStorageException {

        if (!(viewer instanceof Driver)) {
            throw new AccessDeniedException("Only drivers save daily reports.");
        }

        DailyReport report = buildTodayReport();
        Owner owner = getDriverOwner();

        SavedReport saved = new SavedReport(
                System.currentTimeMillis(), report.getDate(),
                viewer.getUsername(), viewer.getFullName(),
                owner == null ? "" : owner.getUsername(), getOwnerName(),
                report.getPassengers(), report.getTotalCollection(),
                report.getTotalExpenses(), report.getBoundaryFee(),
                ReportGenerator.generateTextReport(report));

        List<SavedReport> all = JeepSyncSystem.getSavedReportList();
        int existing = -1;

        for (int i = 0; i < all.size(); i++) {

            SavedReport old = all.get(i);

            if (old.getDate().equals(saved.getDate())
                    && old.getDriverUsername().equalsIgnoreCase(viewer.getUsername())) {

                existing = i;
                break;
            }
        }

        SavedReport replaced = existing >= 0 ? all.set(existing, saved) : null;

        if (existing < 0) {
            all.add(saved);
        }

        try {
            JeepSyncSystem.saveReport(replaced, saved);

        } catch (DataStorageException e) {

            if (replaced != null) {
                all.set(existing, replaced);
            } else {
                all.remove(saved);
            }

            throw e;
        }

        return saved;
    }

    /**
     * Owners see the reports their drivers saved with them as owner,
     * drivers see their own, guests see none. Newest first.
     */
    public List<SavedReport> getSavedReports() {

        List<SavedReport> visible = new ArrayList<>();

        for (SavedReport report : JeepSyncSystem.getSavedReportList()) {

            if (canSee(report)) {
                visible.add(report);
            }
        }

        visible.sort(Comparator.comparing(SavedReport::getDate)
                               .thenComparingLong(SavedReport::getId)
                               .reversed());

        return visible;
    }

    /** True when this user may see the saved report. */
    private boolean canSee(SavedReport report) {

        if (viewer instanceof Owner) {
            return report.getOwnerUsername().equalsIgnoreCase(viewer.getUsername());
        }

        if (viewer instanceof Driver) {
            return report.getDriverUsername().equalsIgnoreCase(viewer.getUsername());
        }

        return false;
    }

    /** Owners delete their drivers' reports; drivers delete their own. */
    public void deleteReport(SavedReport report) throws DataStorageException {

        if (report == null || !canSee(report)) {
            throw new AccessDeniedException("You can only delete reports you can see.");
        }

        List<SavedReport> all = JeepSyncSystem.getSavedReportList();
        int index = all.indexOf(report);

        if (index < 0) {
            return;
        }

        all.remove(index);

        try {
            JeepSyncSystem.deleteSavedReport(report);
        } catch (DataStorageException e) {
            all.add(index, report);
            throw e;
        }
    }
}
