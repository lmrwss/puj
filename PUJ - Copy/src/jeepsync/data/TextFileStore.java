package jeepsync.data;

import java.io.BufferedReader;
import java.io.Closeable;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import jeepsync.exception.DataStorageException;

/**
 * Keeps JeepSync's records in text files (file handling).
 *
 * Used when the database driver is missing, to import the text files
 * into the database the first time it opens, and for exports (CSV,
 * report text files).
 *
 * Every record is saved on one line, with its fields separated by "|".
 * A "|", "\" or line break inside a field is escaped with "\"
 * so names and report text survive saving and loading.
 *
 * Example line in users.txt:
 *   Driver|juan|Juan Dela Cruz|juan@mail.com|5e88...|2026-11-18|maria|1000.0
 */
public class TextFileStore implements Storage {

    private static final char SEPARATOR = '|';
    private static final char ESCAPE = '\\';

    private final File folder;

    /** Data files inside the given folder name, e.g. "data". */
    public TextFileStore(String folderName) {
        this(new File(folderName));
    }

    /** Overloaded: data files inside the given folder. */
    public TextFileStore(File folder) {
        this.folder = folder;
    }

    public File getFolder() {
        return folder;
    }

    @Override
    public String describe() {
        return "text files (" + folder.getPath() + " folder)";
    }

    // ======================================================
    //  STORAGE: each change reads the file, changes it, saves it
    // ======================================================

    @Override
    public List<String[]> readAll(Table table, String accountUsername)
            throws DataStorageException {

        return readRecords(table.fileName(accountUsername));
    }

    @Override
    public void insert(Table table, String accountUsername, Storable record)
            throws DataStorageException {

        List<String[]> rows = readAll(table, accountUsername);

        rows.add(record.toFields());

        writeRows(table.fileName(accountUsername), rows);
    }

    @Override
    public void update(Table table, String accountUsername, Storable oldRecord, Storable newRecord)
            throws DataStorageException {

        List<String[]> rows = readAll(table, accountUsername);

        int index = indexOf(rows, table, table.keyOf(oldRecord.toFields()));

        if (index >= 0) {
            rows.set(index, newRecord.toFields());
        } else {
            rows.add(newRecord.toFields());   // was not saved yet
        }

        writeRows(table.fileName(accountUsername), rows);
    }

    @Override
    public void delete(Table table, String accountUsername, Storable record)
            throws DataStorageException {

        List<String[]> rows = readAll(table, accountUsername);

        int index = indexOf(rows, table, table.keyOf(record.toFields()));

        if (index >= 0) {
            rows.remove(index);
            writeRows(table.fileName(accountUsername), rows);
        }
    }

    @Override
    public void deleteAll(Table table, String accountUsername) throws DataStorageException {
        writeRows(table.fileName(accountUsername), new ArrayList<>());
    }

    private static int indexOf(List<String[]> rows, Table table, String key) {

        for (int i = 0; i < rows.size(); i++) {

            if (table.keyOf(rows.get(i)).equals(key)) {
                return i;
            }
        }

        return -1;
    }

    // ======================================================
    //  READING AND WRITING FILES
    // ======================================================

    /**
     * Reads every record of a data file.
     * A file that does not exist yet simply has no records.
     */
    private List<String[]> readRecords(String fileName) throws DataStorageException {

        File file = new File(folder, fileName);
        List<String[]> records = new ArrayList<>();

        if (!file.exists()) {
            return records;
        }

        BufferedReader reader = null;

        try {
            reader = new BufferedReader(new InputStreamReader(
                    new FileInputStream(file), StandardCharsets.UTF_8));

            String line;

            while ((line = reader.readLine()) != null) {

                if (!line.trim().isEmpty()) {
                    records.add(splitFields(line));
                }
            }

        } catch (IOException e) {

            throw new DataStorageException(
                    "Could not read " + file.getPath() + ".", e);

        } finally {

            // always runs, even when reading failed
            closeQuietly(reader);
        }

        return records;
    }

    /** Saves all rows to a data file, replacing what was there. */
    private void writeRows(String fileName, List<String[]> rows) throws DataStorageException {

        StringBuilder text = new StringBuilder();

        for (String[] fields : rows) {
            text.append(joinFields(fields))
                .append(System.lineSeparator());
        }

        writeTextFile(new File(folder, fileName), text.toString());
    }

    /** Saves plain text to any file, e.g. an exported report or CSV. */
    public static void writeTextFile(File file, String text) throws DataStorageException {

        File parent = file.getAbsoluteFile().getParentFile();

        if (parent != null && !parent.exists() && !parent.mkdirs()) {
            throw new DataStorageException(
                    "Could not create the folder " + parent.getPath() + ".", null);
        }

        Writer writer = null;

        try {
            writer = new OutputStreamWriter(
                    new FileOutputStream(file), StandardCharsets.UTF_8);

            writer.write(text);
            writer.flush();

        } catch (IOException e) {

            throw new DataStorageException(
                    "Could not save " + file.getPath() + ".", e);

        } finally {

            closeQuietly(writer);
        }
    }

    // ======================================================
    //  LINE FORMAT
    // ======================================================

    static String joinFields(String[] fields) {

        StringBuilder line = new StringBuilder();

        for (int i = 0; i < fields.length; i++) {

            if (i > 0) {
                line.append(SEPARATOR);
            }

            line.append(escape(fields[i]));
        }

        return line.toString();
    }

    static String[] splitFields(String line) {

        List<String> fields = new ArrayList<>();
        StringBuilder current = new StringBuilder();

        for (int i = 0; i < line.length(); i++) {

            char c = line.charAt(i);

            if (c == ESCAPE && i + 1 < line.length()) {

                char next = line.charAt(++i);
                current.append(next == 'n' ? '\n' : next);

            } else if (c == SEPARATOR) {

                fields.add(current.toString());
                current.setLength(0);

            } else {

                current.append(c);
            }
        }

        fields.add(current.toString());

        return fields.toArray(new String[0]);
    }

    private static String escape(String value) {

        if (value == null) {
            return "";
        }

        StringBuilder out = new StringBuilder();

        for (char c : value.toCharArray()) {

            if (c == ESCAPE || c == SEPARATOR) {
                out.append(ESCAPE).append(c);
            } else if (c == '\n') {
                out.append(ESCAPE).append('n');
            } else if (c != '\r') {
                out.append(c);
            }
        }

        return out.toString();
    }

    private static void closeQuietly(Closeable closeable) {

        if (closeable == null) {
            return;
        }

        try {
            closeable.close();
        } catch (IOException ignored) {
            // the data was already read or flushed; nothing more to do
        }
    }
}
