package jeepsync.model;

import java.time.LocalDate;

import jeepsync.data.Storable;

/**
 * An account that has finished (or skipped) the app tour, so the tour
 * doesn't open by itself again when that account signs in.
 * Saved in the "finished_tours" table (or tours.txt).
 *
 * Guests are never saved here: every guest session gets the tour again.
 */
public class FinishedTour implements Storable {

    private final String username;
    private final LocalDate finishedOn;

    public FinishedTour(String username, LocalDate finishedOn) {
        this.username = username;
        this.finishedOn = finishedOn;
    }

    /** The account's username. */
    public String getUsername() {
        return username;
    }

    /** The day the tour was finished or skipped. */
    public LocalDate getFinishedOn() {
        return finishedOn;
    }

    /** username, date (same order as Table.FINISHED_TOURS) */
    @Override
    public String[] toFields() {
        return new String[] { username, finishedOn.toString() };
    }
}
