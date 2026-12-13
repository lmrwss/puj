package jeepsync.service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import jeepsync.data.Storable;
import jeepsync.data.Storage;
import jeepsync.data.Table;
import jeepsync.exception.DataStorageException;

/**
 * The records of one account (its trips or its expenses), loaded from and
 * saved to the Storage: the SQLite database, or the account's own text
 * file (e.g. data/trips_juan.txt) when the database cannot be used.
 *
 * TripManager and ExpenseManager extend this class, so loading, saving and
 * undoing a change that could not be saved are written only once
 * (inheritance). T is the kind of record kept, e.g. TripRecord or Expense
 * (generics).
 *
 * A manager without a Storage is temporary (guests): nothing is saved
 * and the records are gone when the guest logs out.
 */
public abstract class RecordManager<T extends Storable> {

    private final String accountUsername;
    private final Storage storage;
    private final List<T> records = new ArrayList<>();

    /** The records of one account (no storage for a guest). */
    protected RecordManager(String accountUsername, Storage storage) {
        this.accountUsername = accountUsername;
        this.storage = storage;
    }

    /** Which table (or text file) these records are kept in. */
    protected abstract Table table();

    /** Turns one saved row back into a record, or null when the row is damaged. */
    protected abstract T parse(String[] fields);

    /** True when nothing is saved (guests). */
    public boolean isTemporary() {
        return storage == null;
    }

    // ======================================================
    //  LOADING
    // ======================================================

    public void load() throws DataStorageException {

        records.clear();

        if (isTemporary()) {
            return;
        }

        for (String[] fields : storage.readAll(table(), accountUsername)) {

            T record = parse(fields);

            if (record != null) {
                records.add(record);   // a damaged row is skipped, the rest still load
            }
        }
    }

    // ======================================================
    //  CHANGES: each one is undone if it cannot be saved
    // ======================================================

    protected T addRecord(T record) throws DataStorageException {

        records.add(record);

        try {
            if (!isTemporary()) {
                storage.insert(table(), accountUsername, record);
            }
        } catch (DataStorageException e) {
            records.remove(record);
            throw e;
        }

        return record;
    }

    /** Swaps one record for another and saves. */
    protected T replaceRecord(int index, T record) throws DataStorageException {

        T old = records.set(index, record);

        try {
            if (!isTemporary()) {
                storage.update(table(), accountUsername, old, record);
            }
        } catch (DataStorageException e) {
            records.set(index, old);
            throw e;
        }

        return record;
    }

    /** Removes one record and saves. */
    protected T removeRecord(int index) throws DataStorageException {

        T removed = records.remove(index);

        try {
            if (!isTemporary()) {
                storage.delete(table(), accountUsername, removed);
            }
        } catch (DataStorageException e) {
            records.add(index, removed);
            throw e;
        }

        return removed;
    }

    /** Removes every record and saves. */
    protected void removeAllRecords() throws DataStorageException {

        List<T> backup = new ArrayList<>(records);

        records.clear();

        try {
            if (!isTemporary()) {
                storage.deleteAll(table(), accountUsername);
            }
        } catch (DataStorageException e) {
            records.addAll(backup);
            throw e;
        }
    }

    // ======================================================
    //  READING
    // ======================================================

    /** The live list, for subclasses to search and total (read only by convention). */
    protected List<T> records() {
        return records;
    }

    /** A copy of every record, in the order they were added; it cannot be changed. */
    protected List<T> copyOfRecords() {
        return Collections.unmodifiableList(new ArrayList<>(records));
    }

    /** How many records there are. */
    public int size() {
        return records.size();
    }
}
