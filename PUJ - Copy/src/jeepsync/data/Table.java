package jeepsync.data;

/**
 * The kinds of records JeepSync saves, and how each one is stored:
 * as a text file (TextFileStore) or as a database table (DatabaseStore).
 *
 * Each column lines up with one field of the record's toFields(),
 * in the same order. Trips and expenses belong to one account, so their
 * tables also get a "username" column and their text files are named
 * after the account, e.g. trips_juan.txt.
 *
 * The SQL is built from the column lists, for example for TRIPS:
 *   INSERT INTO trips (username, id, origin, ...) VALUES (?, ?, ?, ...)
 *   UPDATE trips SET id = ?, origin = ?, ... WHERE username = ? AND id = ?
 *   DELETE FROM trips WHERE username = ? AND id = ?
 */
public enum Table {

    USERS("users", "users.txt", false, 1,
            new String[] { "role", "username", "full_name", "email", "password_hash",
                           "created_at", "owner_username", "boundary_fee",
                           "last_name", "first_name", "middle_initial" },
            new String[] { "TEXT", "TEXT", "TEXT", "TEXT", "TEXT",
                           "TEXT", "TEXT", "REAL",
                           "TEXT", "TEXT", "TEXT" }) {

        /*
         * Users have a different number of fields per role:
         *   Commuter: role, username, full name, email, hash, created
         *   Driver:   ... , owner username, fee for "Other owner"
         *   Owner:    ... , boundary fee
         * then the three parts of the name: last, first, middle initial.
         * The table always has both role columns; the unused one stays empty.
         * (Accounts saved before the name had three parts have none:
         * their full name is split when they load, see PersonName.)
         */
        @Override
        public String[] toColumns(String[] fields) {

            String[] columns = super.toColumns(fields);
            String role = field(fields, 0);
            int extra = extraFields(role);

            columns[6] = "Driver".equals(role) ? field(fields, 6) : "";
            columns[7] = "Driver".equals(role) ? field(fields, 7)
                       : "Owner".equals(role) ? field(fields, 6) : "";

            for (int i = 0; i < NAME_PARTS; i++) {
                columns[NAME_COLUMN + i] = field(fields, 6 + extra + i);
            }

            return columns;
        }

        @Override
        public String[] toFields(String[] columns) {

            String role = columns[0];
            int extra = extraFields(role);

            String[] fields = new String[6 + extra + NAME_PARTS];
            System.arraycopy(columns, 0, fields, 0, 6);

            if ("Driver".equals(role)) {
                fields[6] = columns[6];
                fields[7] = columns[7];
            } else if ("Owner".equals(role)) {
                fields[6] = columns[7];
            }

            for (int i = 0; i < NAME_PARTS; i++) {
                fields[6 + extra + i] = field(columns, NAME_COLUMN + i);
            }

            return fields;
        }
    },

    TRIPS("trips", "trips", true, 0,
            new String[] { "id", "origin", "destination", "passenger_type",
                           "fare", "regular_fare", "recorded_at" },
            new String[] { "INTEGER", "TEXT", "TEXT", "TEXT",
                           "REAL", "REAL", "TEXT" }),

    EXPENSES("expenses", "expenses", true, 3,
            new String[] { "expense_date", "description", "payment_method",
                           "reference_no", "amount", "status" },
            new String[] { "TEXT", "TEXT", "TEXT",
                           "TEXT", "REAL", "TEXT" }) {

        /*
         * Expenses used to have a category (Fuel, Maintenance, ...) as their
         * third field. Lines saved back then have 7 fields: the category is
         * dropped so they load like new ones. (An older database keeps its
         * unused "category" column; the SQL names its columns, so it is
         * simply left out.)
         */
        @Override
        public String[] toColumns(String[] fields) {

            if (fields.length == OLD_EXPENSE_FIELDS) {

                String[] withoutCategory = new String[fields.length - 1];

                withoutCategory[0] = fields[0];
                withoutCategory[1] = fields[1];
                System.arraycopy(fields, 3, withoutCategory, 2, fields.length - 3);

                fields = withoutCategory;
            }

            return super.toColumns(fields);
        }
    },

    SAVED_REPORTS("saved_reports", "reports.txt", false, 0,
            new String[] { "id", "report_date", "driver_username", "driver_name",
                           "owner_username", "owner_name", "passengers",
                           "total_collection", "total_expenses", "boundary_fee", "report_text" },
            new String[] { "INTEGER", "TEXT", "TEXT", "TEXT",
                           "TEXT", "TEXT", "INTEGER",
                           "REAL", "REAL", "REAL", "TEXT" }),

    /** accounts that finished or skipped the app tour (one row each) */
    FINISHED_TOURS("finished_tours", "tours.txt", false, 0,
            new String[] { "username", "finished_on" },
            new String[] { "TEXT", "TEXT" });

    /** the column that says which account a trip or expense belongs to */
    public static final String ACCOUNT_COLUMN = "username";

    /** expenses saved while they still had a category */
    private static final int OLD_EXPENSE_FIELDS = 7;

    /** users: last name, first name, middle initial (from column 8 on) */
    private static final int NAME_PARTS = 3;
    private static final int NAME_COLUMN = 8;

    /**
     * How many fields a role saves after the common six:
     * a driver 2 (owner, fee), an owner 1 (fee), a commuter none.
     */
    public static int extraFields(String role) {
        return "Driver".equals(role) ? 2 : "Owner".equals(role) ? 1 : 0;
    }

    private final String tableName;
    private final String fileName;
    private final boolean perAccount;
    private final int keyField;
    private final String[] columns;
    private final String[] types;

    Table(String tableName, String fileName, boolean perAccount, int keyField,
          String[] columns, String[] types) {

        this.tableName = tableName;
        this.fileName = fileName;
        this.perAccount = perAccount;
        this.keyField = keyField;
        this.columns = columns;
        this.types = types;
    }

    public String getTableName() {
        return tableName;
    }

    /** true for trips and expenses: every account has its own */
    public boolean isPerAccount() {
        return perAccount;
    }

    /** users.txt, reports.txt, or trips_juan.txt / expenses_juan.txt */
    public String fileName(String accountUsername) {
        return perAccount ? fileName + "_" + accountUsername + ".txt" : fileName;
    }

    public String[] getColumns() {
        return columns.clone();
    }

    /** "TEXT", "INTEGER" or "REAL" for one column */
    public String typeOf(int column) {
        return types[column];
    }

    public String keyColumn() {
        return columns[keyField];
    }

    public String keyType() {
        return types[keyField];
    }

    /** the value that identifies a record, e.g. a trip's id or an expense's reference no. */
    public String keyOf(String[] fields) {
        return toColumns(fields)[keyField];
    }

    /** A record's fields, one per column (missing ones empty). */
    public String[] toColumns(String[] fields) {

        String[] row = new String[columns.length];

        for (int i = 0; i < row.length; i++) {
            row[i] = field(fields, i);
        }

        return row;
    }

    /** One table row back into the fields the record's parse() expects. */
    public String[] toFields(String[] columns) {
        return columns.clone();
    }

    static String field(String[] fields, int index) {
        return index < fields.length && fields[index] != null ? fields[index] : "";
    }

    // ======================================================
    //  SQL
    // ======================================================

    public String createTableSql() {

        StringBuilder sql = new StringBuilder("CREATE TABLE IF NOT EXISTS ")
                .append(tableName).append(" (");

        if (perAccount) {
            sql.append(ACCOUNT_COLUMN).append(" TEXT NOT NULL, ");
        }

        for (int i = 0; i < columns.length; i++) {
            sql.append(columns[i]).append(' ').append(types[i]).append(", ");
        }

        sql.append("PRIMARY KEY (")
           .append(perAccount ? ACCOUNT_COLUMN + ", " : "")
           .append(keyColumn())
           .append("))");

        return sql.toString();
    }

    /**
     * Adds a column a database made by an older JeepSync does not have yet,
     * e.g. ALTER TABLE users ADD COLUMN last_name TEXT
     */
    public String addColumnSql(int column) {
        return "ALTER TABLE " + tableName + " ADD COLUMN " + columns[column] + " " + types[column];
    }

    /** the columns the table really has (one row per column, its name in "name") */
    public String tableInfoSql() {
        return "PRAGMA table_info(" + tableName + ")";
    }

    /** rows come back in the order they were added (SQLite's rowid) */
    public String selectSql() {

        return "SELECT " + String.join(", ", columns) + " FROM " + tableName
                + (perAccount ? " WHERE " + ACCOUNT_COLUMN + " = ?" : "")
                + " ORDER BY rowid";
    }

    public String insertSql() {

        String names = (perAccount ? ACCOUNT_COLUMN + ", " : "") + String.join(", ", columns);

        StringBuilder marks = new StringBuilder();

        for (int i = 0; i < columns.length + (perAccount ? 1 : 0); i++) {
            marks.append(i == 0 ? "?" : ", ?");
        }

        return "INSERT INTO " + tableName + " (" + names + ") VALUES (" + marks + ")";
    }

    /** sets every column, found by the record's old key */
    public String updateSql() {

        StringBuilder set = new StringBuilder();

        for (int i = 0; i < columns.length; i++) {
            set.append(i == 0 ? "" : ", ").append(columns[i]).append(" = ?");
        }

        return "UPDATE " + tableName + " SET " + set + whereKey();
    }

    public String deleteSql() {
        return "DELETE FROM " + tableName + whereKey();
    }

    /** every row of one account (trips, expenses) or of the whole table */
    public String deleteAllSql() {

        return "DELETE FROM " + tableName
                + (perAccount ? " WHERE " + ACCOUNT_COLUMN + " = ?" : "");
    }

    public String countSql() {
        return "SELECT COUNT(*) FROM " + tableName;
    }

    private String whereKey() {

        return " WHERE " + (perAccount ? ACCOUNT_COLUMN + " = ? AND " : "")
                + keyColumn() + " = ?";
    }
}
