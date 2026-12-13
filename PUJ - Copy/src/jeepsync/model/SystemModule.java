package jeepsync.model;

/**
 * The modules (pages) of JeepSync, in sidebar order.
 * Which ones a user may open depends on their role (see User.getAllowedModules()).
 */
public enum SystemModule {

    DASHBOARD("Dashboard"),
    FARE_CALCULATOR("Fare Calculator"),
    TRIP_VIEWER("Trip Viewer"),
    EXPENSE_VIEWER("Expense Viewer"),
    REPORT_VIEWER("Report Viewer"),
    PROFILE("Profile"),
    ABOUT("About");          // every role has this one

    private final String label;

    SystemModule(String label) {
        this.label = label;
    }

    /** Name shown in the sidebar. */
    public String getLabel() {
        return label;
    }

    /** Shows the label in lists. */
    @Override
    public String toString() {
        return label;
    }
}
