package jeepsync.data;

import java.util.List;

import jeepsync.exception.DataStorageException;

/**
 * Where JeepSync keeps its records (abstraction).
 *
 * Two classes implement it, and the rest of the program does not know
 * which one it is using (polymorphism):
 *   DatabaseStore - an SQLite database through JDBC (used normally)
 *   TextFileStore - text files in the data folder (used when the
 *                   database driver is missing)
 *
 * accountUsername says whose trips or expenses are meant; it is
 * ignored for users and saved reports, which every account shares.
 */
public interface Storage {

    /** e.g. "SQLite database (data/jeepsync.db)", shown to the user */
    String describe();

    /** Every record of a table (or of one account), in the order they were added. */
    List<String[]> readAll(Table table, String accountUsername) throws DataStorageException;

    /** Create: saves a new record. */
    void insert(Table table, String accountUsername, Storable record) throws DataStorageException;

    /** Update: replaces oldRecord (found by its key) with newRecord. */
    void update(Table table, String accountUsername, Storable oldRecord, Storable newRecord)
            throws DataStorageException;

    /** Delete: removes one record (found by its key). */
    void delete(Table table, String accountUsername, Storable record) throws DataStorageException;

    /** Deletes every record of one account (trips, expenses) or of the whole table. */
    void deleteAll(Table table, String accountUsername) throws DataStorageException;
}
