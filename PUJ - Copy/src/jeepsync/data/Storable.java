package jeepsync.data;

/**
 * A record that JeepSync can save.
 *
 * Users, trips, expenses and saved reports all implement this interface,
 * so a Storage (the database or the text files) can save any of them the
 * same way (abstraction + polymorphism).
 */
public interface Storable {

    /** The values of this record, in the order of the table's columns
        (and of the fields on one line of a text file). */
    String[] toFields();
}
