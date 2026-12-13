package jeepsync.ui;

/**
 * A page that reloads its figures whenever it is opened from the sidebar,
 * so it always shows the latest trips, expenses and reports.
 */
public interface Refreshable {

    void refresh();
}
