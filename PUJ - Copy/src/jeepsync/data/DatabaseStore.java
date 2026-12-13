package jeepsync.data;

import java.io.File;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import jeepsync.exception.DataStorageException;

/**
 * Keeps JeepSync's records in an SQLite database, through JDBC.
 *
 * The whole database is one file, data/jeepsync.db, so no database server
 * has to be installed. The SQLite JDBC driver (lib/sqlite-jdbc-*.jar) must
 * be on the class path; run.bat adds it.
 *
 * Every change runs one SQL statement (CRUD):
 *   create   -> INSERT        retrieve -> SELECT
 *   update   -> UPDATE        delete   -> DELETE
 * Values are passed with PreparedStatement "?" placeholders, never pasted
 * into the SQL text, so a name like O'Brien cannot break a query.
 * The SQL of each table is built in the Table enum.
 */
public class DatabaseStore implements Storage {

    /** the driver class inside lib/sqlite-jdbc-*.jar */
    public static final String DRIVER_CLASS = "org.sqlite.JDBC";

    private final File file;
    private final String url;

    /** A database in the given file, e.g. data/jeepsync.db. */
    public DatabaseStore(File file) {
        this.file = file;
        this.url = "jdbc:sqlite:" + file.getPath();
    }

    public File getFile() {
        return file;
    }

    @Override
    public String describe() {
        return "SQLite database (" + file.getPath() + ")";
    }

    // ======================================================
    //  CONNECTING
    // ======================================================

    /**
     * Loads the JDBC driver and creates the tables that do not exist yet.
     * Throws if the driver is missing or the database cannot be opened.
     */
    public void open() throws DataStorageException {

        try {
            Class.forName(DRIVER_CLASS);
        } catch (ClassNotFoundException e) {
            throw new DataStorageException(
                    "The SQLite JDBC driver (lib/sqlite-jdbc jar) was not found.", e);
        }

        File folder = file.getAbsoluteFile().getParentFile();

        if (folder != null && !folder.exists() && !folder.mkdirs()) {
            throw new DataStorageException(
                    "Could not create the folder " + folder.getPath() + ".", null);
        }

        try (Connection connection = connect();
             Statement statement = connection.createStatement()) {

            for (Table table : Table.values()) {
                statement.executeUpdate(table.createTableSql());
                addMissingColumns(statement, table);
            }

        } catch (SQLException e) {
            throw failure("open", e);
        }
    }

    /**
     * A database made by an older JeepSync keeps its tables, so a column added
     * since then (e.g. the users' last_name, first_name, middle_initial) is
     * added here. Rows saved before have it empty.
     */
    private static void addMissingColumns(Statement statement, Table table) throws SQLException {

        Set<String> existing = new HashSet<>();

        try (ResultSet info = statement.executeQuery(table.tableInfoSql())) {
            while (info.next()) {
                existing.add(info.getString("name").toLowerCase(Locale.ROOT));
            }
        }

        String[] columns = table.getColumns();

        for (int i = 0; i < columns.length; i++) {

            if (!existing.contains(columns[i].toLowerCase(Locale.ROOT))) {
                statement.executeUpdate(table.addColumnSql(i));
            }
        }
    }

    private Connection connect() throws SQLException {
        return DriverManager.getConnection(url);
    }

    /** true when no account has been saved yet */
    public boolean isEmpty() throws DataStorageException {

        try (Connection connection = connect();
             Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery(Table.USERS.countSql())) {

            return result.next() && result.getInt(1) == 0;

        } catch (SQLException e) {
            throw failure("read", e);
        }
    }

    // ======================================================
    //  RETRIEVE (SELECT)
    // ======================================================

    @Override
    public List<String[]> readAll(Table table, String accountUsername)
            throws DataStorageException {

        List<String[]> rows = new ArrayList<>();
        int columnCount = table.getColumns().length;

        try (Connection connection = connect();
             PreparedStatement statement = connection.prepareStatement(table.selectSql())) {

            if (table.isPerAccount()) {
                statement.setString(1, accountUsername);
            }

            try (ResultSet result = statement.executeQuery()) {

                while (result.next()) {

                    String[] columns = new String[columnCount];

                    for (int i = 0; i < columnCount; i++) {
                        columns[i] = readValue(result, i + 1, table.typeOf(i));
                    }

                    rows.add(table.toFields(columns));
                }
            }

        } catch (SQLException e) {
            throw failure("read", e);
        }

        return rows;
    }

    // ======================================================
    //  CREATE (INSERT)
    // ======================================================

    @Override
    public void insert(Table table, String accountUsername, Storable record)
            throws DataStorageException {

        try (Connection connection = connect()) {

            insertRow(connection, table, accountUsername, record.toFields());

        } catch (SQLException | NumberFormatException e) {
            throw failure("save to", e);
        }
    }

    private static void insertRow(Connection connection, Table table, String accountUsername,
                                  String[] fields) throws SQLException {

        try (PreparedStatement statement = connection.prepareStatement(table.insertSql())) {

            int next = 1;

            if (table.isPerAccount()) {
                statement.setString(next++, accountUsername);
            }

            bindColumns(statement, next, table, fields);

            statement.executeUpdate();
        }
    }

    // ======================================================
    //  UPDATE
    // ======================================================

    @Override
    public void update(Table table, String accountUsername, Storable oldRecord, Storable newRecord)
            throws DataStorageException {

        try (Connection connection = connect();
             PreparedStatement statement = connection.prepareStatement(table.updateSql())) {

            int next = bindColumns(statement, 1, table, newRecord.toFields());

            bindKey(statement, next, table, accountUsername, oldRecord);

            if (statement.executeUpdate() == 0) {
                // it was never saved: add it instead
                insertRow(connection, table, accountUsername, newRecord.toFields());
            }

        } catch (SQLException | NumberFormatException e) {
            throw failure("save to", e);
        }
    }

    // ======================================================
    //  DELETE
    // ======================================================

    @Override
    public void delete(Table table, String accountUsername, Storable record)
            throws DataStorageException {

        try (Connection connection = connect();
             PreparedStatement statement = connection.prepareStatement(table.deleteSql())) {

            bindKey(statement, 1, table, accountUsername, record);

            statement.executeUpdate();

        } catch (SQLException | NumberFormatException e) {
            throw failure("delete from", e);
        }
    }

    @Override
    public void deleteAll(Table table, String accountUsername) throws DataStorageException {

        try (Connection connection = connect();
             PreparedStatement statement = connection.prepareStatement(table.deleteAllSql())) {

            if (table.isPerAccount()) {
                statement.setString(1, accountUsername);
            }

            statement.executeUpdate();

        } catch (SQLException e) {
            throw failure("delete from", e);
        }
    }

    // ======================================================
    //  FIRST START: COPY THE OLD TEXT FILES IN
    // ======================================================

    /**
     * Copies every account, each account's trips and expenses, and the saved
     * reports from another storage (the old text files) into this database.
     * It is one transaction: either all of it is copied or none of it.
     * A damaged or repeated line is skipped. Returns how many were copied.
     */
    public int importFrom(Storage source) throws DataStorageException {

        Connection connection = null;
        int copied = 0;

        try {
            connection = connect();
            connection.setAutoCommit(false);

            List<String[]> users = source.readAll(Table.USERS, null);

            for (String[] user : users) {

                copied += copyRow(connection, Table.USERS, null, user);

                String username = Table.field(user, 1);

                for (String[] trip : source.readAll(Table.TRIPS, username)) {
                    copied += copyRow(connection, Table.TRIPS, username, trip);
                }

                for (String[] expense : source.readAll(Table.EXPENSES, username)) {
                    copied += copyRow(connection, Table.EXPENSES, username, expense);
                }
            }

            for (String[] report : source.readAll(Table.SAVED_REPORTS, null)) {
                copied += copyRow(connection, Table.SAVED_REPORTS, null, report);
            }

            for (String[] tour : source.readAll(Table.FINISHED_TOURS, null)) {
                copied += copyRow(connection, Table.FINISHED_TOURS, null, tour);
            }

            connection.commit();

            return copied;

        } catch (SQLException e) {

            rollbackQuietly(connection);
            throw failure("copy the text files into", e);

        } catch (DataStorageException e) {

            rollbackQuietly(connection);
            throw e;

        } finally {

            // always runs: the connection is closed whatever happened
            closeQuietly(connection);
        }
    }

    /** 1 when the row was copied, 0 when it was damaged or already there */
    private static int copyRow(Connection connection, Table table, String accountUsername,
                               String[] fields) {

        try {
            insertRow(connection, table, accountUsername, fields);
            return 1;
        } catch (SQLException | NumberFormatException e) {
            return 0;
        }
    }

    // ======================================================
    //  VALUES: Java strings <-> typed SQL columns
    // ======================================================

    /** Fills the "?" of every column; returns the number of the next "?". */
    private static int bindColumns(PreparedStatement statement, int first, Table table,
                                   String[] fields) throws SQLException {

        String[] columns = table.toColumns(fields);

        for (int i = 0; i < columns.length; i++) {
            bindValue(statement, first + i, table.typeOf(i), columns[i]);
        }

        return first + columns.length;
    }

    /** Fills "WHERE [username = ? AND] key = ?" with the record's key. */
    private static void bindKey(PreparedStatement statement, int next, Table table,
                                String accountUsername, Storable record) throws SQLException {

        if (table.isPerAccount()) {
            statement.setString(next++, accountUsername);
        }

        bindValue(statement, next, table.keyType(), table.keyOf(record.toFields()));
    }

    /** "1200.5" into a REAL column is saved as the number 1200.5, and so on. */
    private static void bindValue(PreparedStatement statement, int index, String type,
                                  String value) throws SQLException {

        boolean empty = value == null || value.isEmpty();

        switch (type) {

            case "INTEGER":
                if (empty) {
                    statement.setNull(index, Types.BIGINT);
                } else {
                    statement.setLong(index, Long.parseLong(value));
                }
                break;

            case "REAL":
                if (empty) {
                    statement.setNull(index, Types.DOUBLE);
                } else {
                    statement.setDouble(index, Double.parseDouble(value));
                }
                break;

            default:
                statement.setString(index, empty ? "" : value);
                break;
        }
    }

    private static String readValue(ResultSet result, int column, String type)
            throws SQLException {

        switch (type) {

            case "INTEGER": {
                long number = result.getLong(column);
                return result.wasNull() ? "" : String.valueOf(number);
            }

            case "REAL": {
                double number = result.getDouble(column);
                return result.wasNull() ? "" : String.valueOf(number);
            }

            default: {
                String text = result.getString(column);
                return text == null ? "" : text;
            }
        }
    }

    // ======================================================
    //  ERRORS
    // ======================================================

    private DataStorageException failure(String action, Exception cause) {

        return new DataStorageException(
                "Could not " + action + " the database " + file.getPath()
                + " (" + cause.getMessage() + ").", cause);
    }

    private static void rollbackQuietly(Connection connection) {

        if (connection == null) {
            return;
        }

        try {
            connection.rollback();
        } catch (SQLException ignored) {
            // the transaction is dropped when the connection closes anyway
        }
    }

    private static void closeQuietly(Connection connection) {

        if (connection == null) {
            return;
        }

        try {
            connection.close();
        } catch (SQLException ignored) {
            // nothing more to do
        }
    }
}
