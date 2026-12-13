# 06 — Database and Data Persistence (Part F)

*(Pair with [data-persistence-flow.md](./diagrams/data-persistence-flow.md).)*

---

## 1. Simple Explanation: Model Object vs. Database Record vs. Database Table
Panelists love asking beginners to distinguish these three terms. Use this crystal-clear analogy:
- **Database Table** (e.g., `trips` inside `data/jeepsync.db`): Like an entire **spreadsheet sheet** on your hard drive with named columns (`username`, `id`, `origin`, `destination`, `passenger_type`, `fare`, `regular_fare`, `recorded_at`). It survives even after you close the program or turn off the computer.
- **Database Record / Row**: **One single horizontal row** inside that SQLite table (or one pipe-separated line inside `data/trips_juan.txt`), storing raw `TEXT`, `INTEGER`, and `REAL` values for one saved trip.
- **Model Object** (e.g., an instance of `TripRecord` in Java RAM): A **live Java object in memory** created with `new TripRecord(...)` that has strongly typed Java fields (`PassengerType`, `LocalDateTime`, `double`) and behavior methods like `getDiscount()`.
  - **Saving (Serialization):** `TripRecord.toFields()` converts the **Model Object** $\rightarrow$ `String[]` $\rightarrow$ `DatabaseStore` binds typed SQL values into a **Database Record** inside the **Database Table**.
  - **Loading (Deserialization):** `DatabaseStore.readAll()` reads each **Database Record** from the **Database Table** $\rightarrow$ `String[]` $\rightarrow$ `TripManager.parse()` constructs a live `TripRecord` **Model Object** in RAM.

---

## 2. Actual SQLite Database Schema (`CONFIRMED` — [Table.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/data/Table.java#L17-L131,L226-L245))

Database file path: **`data/jeepsync.db`** (JDBC URL: `jdbc:sqlite:data\jeepsync.db`).
All 5 tables are defined once in the `Table` enum:

### Table 1: `users` (`perAccount = false`, fallback file: `data/users.txt`)
| Column | SQLite Type | Primary Key? | Role Usage & Purpose |
|---|---|:---:|---|
| `role` | `TEXT` | No | `"Commuter"`, `"Driver"`, or `"Owner"` |
| `username` | `TEXT` | **PK** (`keyField = 1`) | Unique account handle (`3–20` chars) |
| `full_name` | `TEXT` | No | Formatted display name, e.g., `"Juan D. Dela Cruz"` |
| `email` | `TEXT` | No | Account email address |
| `password_hash` | `TEXT` | No | 64-char hex SHA-256 hash |
| `created_at` | `TEXT` | No | ISO date (`YYYY-MM-DD`) |
| `owner_username` | `TEXT` | No | Used by `Driver` (chosen owner's username, `"other"`, or `""`); `""` for others |
| `boundary_fee` | `REAL` | No | Used by `Owner` (their daily fee) and `Driver` (`otherOwnerFee`); `NULL` for `Commuter` |
| `last_name` | `TEXT` | No | Structured surname (`PersonName`) |
| `first_name` | `TEXT` | No | Structured given name (`PersonName`) |
| `middle_initial` | `TEXT` | No | Optional 1–2 letter initial without dot (`"D"` or `""`) |

### Table 2: `trips` (`perAccount = true`, fallback file: `data/trips_<username>.txt`)
- **Columns:** `username TEXT NOT NULL`, `id INTEGER`, `origin TEXT`, `destination TEXT`, `passenger_type TEXT`, `fare REAL`, `regular_fare REAL`, `recorded_at TEXT`
- **Composite Primary Key:** `PRIMARY KEY (username, id)`

### Table 3: `expenses` (`perAccount = true`, fallback file: `data/expenses_<username>.txt`)
- **Columns:** `username TEXT NOT NULL`, `expense_date TEXT`, `description TEXT`, `payment_method TEXT`, `reference_no TEXT`, `amount REAL`, `status TEXT`
- **Composite Primary Key:** `PRIMARY KEY (username, reference_no)` (`keyField = 3`)

### Table 4: `saved_reports` (`perAccount = false`, fallback file: `data/reports.txt`)
- **Columns:** `id INTEGER`, `report_date TEXT`, `driver_username TEXT`, `driver_name TEXT`, `owner_username TEXT`, `owner_name TEXT`, `passengers INTEGER`, `total_collection REAL`, `total_expenses REAL`, `boundary_fee REAL`, `report_text TEXT`
- **Primary Key:** `PRIMARY KEY (id)` (`keyField = 0`)

### Table 5: `finished_tours` (`perAccount = false`, fallback file: `data/tours.txt`)
- **Columns:** `username TEXT`, `finished_on TEXT`
- **Primary Key:** `PRIMARY KEY (username)` (`keyField = 0`)

---

## 3. How JDBC, `Table`, and `DatabaseStore` Work Together (`CONFIRMED`)

### A. Connection & Initialization (`DatabaseStore.open()`, lines `64–91`)
1. `Class.forName("org.sqlite.JDBC")` verifies `lib/sqlite-jdbc-3.54.1.0.jar` is on the classpath (throwing `DataStorageException` if `ClassNotFoundException` occurs).
2. Creates parent `data/` directory if missing (`folder.mkdirs()`).
3. Opens a JDBC connection via `DriverManager.getConnection("jdbc:sqlite:" + file.getPath())` inside a **`try-with-resources`** block (`try (Connection connection = connect(); Statement statement = connection.createStatement())`), which guarantees automatic `.close()` even if an exception occurs.
4. Loops over `Table.values()` and runs:
   - `table.createTableSql()` $\rightarrow$ `CREATE TABLE IF NOT EXISTS ...`
   - `addMissingColumns(statement, table)` (`lines 98–116`): Runs `PRAGMA table_info(<table>)`, puts existing column names in a `HashSet`, and executes `ALTER TABLE <table> ADD COLUMN <col> <type>` for any missing column! That is **automatic schema evolution** (for example, upgrading an older `users` table to add `last_name`, `first_name`, `middle_initial` without losing old accounts).

### B. Parameterized CRUD SQL (`Table.java:261-312` + `DatabaseStore.java:140-269`)
Every data query uses **`PreparedStatement`** with `?` placeholders—never string concatenation of user values:
- **Retrieve (`readAll`):** `SELECT <cols> FROM <table> [WHERE username = ?] ORDER BY rowid` (`ORDER BY rowid` preserves insertion order!).
- **Create (`insert`):** `INSERT INTO <table> ([username, ]<cols>) VALUES (?, ?, ...)`
- **Update (`update`):** `UPDATE <table> SET col1 = ?, col2 = ?, ... WHERE [username = ? AND ]<keyCol> = ?`. Look at line `224`: `if (statement.executeUpdate() == 0)` (zero rows matched), it automatically falls back to `insertRow(...)` (upsert safety!).
- **Delete (`delete` / `deleteAll`):** `DELETE FROM <table> WHERE [username = ? AND ]<keyCol> = ?` and `DELETE FROM <table> [WHERE username = ?]`.

### C. String-to-SQL Type Conversion (`bindValue` & `readValue`, lines `377–426`)
Because `Storable.toFields()` returns `String[]`, `DatabaseStore.bindValue()` inspects `table.typeOf(i)`:
- `"INTEGER"` $\rightarrow$ `Long.parseLong(value)` via `statement.setLong(index, ...)` (or `statement.setNull(index, Types.BIGINT)` if empty).
- `"REAL"` $\rightarrow$ `Double.parseDouble(value)` via `statement.setDouble(index, ...)` (or `statement.setNull(index, Types.DOUBLE)` if empty — e.g., a `Commuter`'s unused `boundary_fee` column!).
- `"TEXT"` $\rightarrow$ `statement.setString(index, ...)`.

---

## 4. Storage Fallback, Legacy Compatibility & First-Start Migration (`CONFIRMED`)

1. **Graceful Fallback (`JeepSyncSystem.chooseStorage()`, lines `85–107`):**
   - Calls `database.open()`. If `DataStorageException` is thrown (e.g., missing JDBC JAR), `storageNotice` records the reason and `chooseStorage()` returns `TextFileStore(DATA_FOLDER)`. Because `UserManager`, `RecordManager`, and `JeepSyncSystem` only talk to the `Storage` interface, **every feature keeps working on `.txt` files!**
2. **Atomic First-Run Import (`DatabaseStore.importFrom(Storage source)`, lines `281–334`):**
   - When `database.isEmpty()` (`SELECT COUNT(*) FROM users` == 0) **and** `data/users.txt` exists (`JeepSyncSystem.java:93`), `importFrom(files)` turns off auto-commit (`connection.setAutoCommit(false)`), copies all users, each user's trips and expenses, saved reports, and finished tours, and calls `connection.commit()`.
   - If any `SQLException` or `DataStorageException` occurs mid-import, `catch` calls `rollbackQuietly(connection)` (all-or-nothing atomicity!), and `finally` calls `closeQuietly(connection)`.
3. **Pipe-Escaped Text Format (`TextFileStore.java:221-287`):**
   - Joins fields with `|`. Any `|` or `\` inside user text (like a description `"Fuel | Oil"`) is escaped as `\|` or `\\`, and newlines inside `SavedReport.reportText` become `\n`, so multi-line receipts fit cleanly onto a single line in `data/reports.txt`!
4. **Backward Compatibility for Legacy Records:**
   - `Table.EXPENSES.toColumns()` (`Table.java:99-113`) detects old 7-field expense lines (which had a `Category` column at index 2) and strips index 2 so old files still load cleanly.
   - `UserManager.savedName()` (`UserManager.java:116-125`) detects older accounts lacking `last_name`/`first_name` columns and splits `full_name` using `PersonName.fromFullName()`.

---

## 5. Honest Database Limitations (Know These for Level 3/4 Panel Questions!)

1. **No SQL `FOREIGN KEY` or `UNIQUE(email)` Constraints (`CONFIRMED` — `Table.java:226-245`):**
   - Referential integrity (deleting a user's trips/expenses/reports and unlinking drivers when an Owner deletes their account) and email uniqueness are enforced **in Java code** (`JeepSyncSystem.deleteAccount()`, `UserManager.findUserByEmail()`), not by SQLite `FOREIGN KEY ... ON DELETE CASCADE` or `UNIQUE` indexes.
2. **Short-Lived Connection Per Query (`CONFIRMED` — `DatabaseStore.java:118-120`):**
   - `connect()` calls `DriverManager.getConnection(url)` on each `readAll`/`insert`/`update`/`delete`. For a single-user local SQLite file this takes `< 1 ms` and avoids file-locking leaks, though a high-throughput server app would use a connection pool (like HikariCP).
3. **Single-User Local File Concurrency (`CONFIRMED`):**
   - `data/jeepsync.db` lives on one desktop machine; two separate computers (e.g., a Driver's laptop and an Owner's office PC) do not share data unless using the same machine/shared folder, and in-memory caches (`UserManager.users`, `SAVED_REPORTS`) are loaded once at `JeepSyncSystem.start()`.
4. **`TextFileStore` Full-File Rewrite (`CONFIRMED` — `TextFileStore.java:70-109`):**
   - In fallback text mode, each `insert`/`update`/`delete` reads all lines and overwrites the file directly ($O(N)$ per write, without a temp-file atomic rename).

---

## 6. Knowledge Check
1. Why can two different drivers both have an expense with reference number `EXP-0001` inside the `expenses` SQLite table without causing a primary-key collision? *(Hint: look at `Table.EXPENSES`'s primary key!)*
2. Why does `Table.selectSql()` end with `ORDER BY rowid`?
3. What happens in `DatabaseStore.importFrom()` if copying fails halfway through—are half the users left inside `jeepsync.db`? Why or why not?
