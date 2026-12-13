# Execution Flow — Data Persistence, Rollback Safety, and SQLite Schema

> [!NOTE]
> **Static Source Model (`CONFIRMED`)**
> Traced from `RecordManager.java:52-139`, `Storable.java:10-15`, `Storage.java:19-39`, `Table.java:17-313`, `DatabaseStore.java:140-269, 353-426`, and `TextFileStore.java:62-287`.

## 1. End-to-End Write & In-Memory Rollback Sequence (Example: Saving a Trip or Expense)

```mermaid
sequenceDiagram
    actor U as Driver / Guest
    participant UI as TripViewerPanel / ExpenseDialog
    participant RM as RecordManager<T extends Storable>
    participant Model as TripRecord / Expense (Storable)
    participant Store as Storage (DatabaseStore or TextFileStore)
    participant Tbl as Table Enum (TRIPS / EXPENSES)
    participant SQLite as data/jeepsync.db (or data/*.txt)

    U->>UI: Submits valid Trip or Expense
    UI->>RM: addTrip(...) / addExpense(...)
    RM->>Model: new TripRecord(...) / new Expense(...)
    RM->>RM: records.add(record) [optimistic in-memory update]

    alt isTemporary() == true (Guest Session: storage == null)
        RM-->>UI: Returns record immediately (RAM only, no disk write)
    else Registered Account (storage != null)
        RM->>Store: insert(table(), accountUsername, record)
        Store->>Model: record.toFields() -> String[]
        alt Store is DatabaseStore (Normal Mode)
            Store->>Tbl: insertSql() -> "INSERT INTO trips (username, id, ...) VALUES (?, ?, ...)"
            Store->>Tbl: toColumns(fields) & typeOf(col)
            Store->>SQLite: Connection -> PreparedStatement (setString / setLong / setDouble) -> executeUpdate()
        else Store is TextFileStore (Fallback Mode)
            Store->>SQLite: readAll() -> append pipe-escaped line ("a|b|c") -> UTF-8 FileOutputStream
        end

        alt Disk / SQL Write Succeeds
            Store-->>RM: void
            RM-->>UI: Returns saved record -> UI refreshes JTable & totals
        else SQLException or IOException
            Store-->>RM: throws DataStorageException
            RM->>RM: records.remove(record) [rolls back RAM list!]
            RM-->>UI: rethrows DataStorageException -> UI shows red error message
        end
    end
```

---

## 2. Entity-Relationship View of the 5 SQLite Tables (`data/jeepsync.db`)

> [!IMPORTANT]
> **Logical vs. Enforced Relationships (`CONFIRMED` — `Table.java:226-245`)**
> `Table.createTableSql()` defines `PRIMARY KEY` constraints on all 5 tables, **not** SQL `FOREIGN KEY` constraints. Relationships between `users` and `trips`, `expenses`, `saved_reports`, and `finished_tours` are **logical relationships enforced in Java** (for example, `JeepSyncSystem.deleteAccount()` and `UserManager.removeAccount()` manually cascade deletes and unlink drivers when an account is deleted).

```mermaid
erDiagram
    USERS {
        TEXT username PK
        TEXT role "Commuter | Driver | Owner"
        TEXT full_name
        TEXT email
        TEXT password_hash "64-char SHA-256 hex"
        TEXT created_at "ISO-8601 LocalDate"
        TEXT owner_username "Driver link to Owner or 'other'"
        REAL boundary_fee "Owner fee or Driver otherOwnerFee"
        TEXT last_name
        TEXT first_name
        TEXT middle_initial
    }

    TRIPS {
        TEXT username PK "Logical FK -> USERS.username"
        INTEGER id PK "Epoch-seeded monotonic long"
        TEXT origin
        TEXT destination
        TEXT passenger_type "Regular | Student | Senior Citizen | PWD"
        REAL fare
        REAL regular_fare
        TEXT recorded_at "ISO-8601 LocalDateTime"
    }

    EXPENSES {
        TEXT username PK "Logical FK -> USERS.username"
        TEXT reference_no PK "EXP-0001, EXP-0002, ..."
        TEXT expense_date "ISO-8601 LocalDate"
        TEXT description
        TEXT payment_method "Cash | GCash | Card"
        REAL amount
        TEXT status "Recorded"
    }

    SAVED_REPORTS {
        INTEGER id PK "System.currentTimeMillis()"
        TEXT report_date "ISO-8601 LocalDate"
        TEXT driver_username "Logical FK -> USERS.username"
        TEXT driver_name
        TEXT owner_username "Logical FK -> USERS.username or empty"
        TEXT owner_name
        INTEGER passengers
        REAL total_collection
        REAL total_expenses
        REAL boundary_fee
        TEXT report_text "Full 41-col receipt snapshot"
    }

    FINISHED_TOURS {
        TEXT username PK "Logical FK -> USERS.username"
        TEXT finished_on "ISO-8601 LocalDate"
    }

    USERS ||--o{ USERS : "Owner linked by Driver.owner_username"
    USERS ||--o{ TRIPS : "owns per-account trips"
    USERS ||--o{ EXPENSES : "owns per-account expenses"
    USERS ||--o{ SAVED_REPORTS : "submits as driver / views as owner"
    USERS ||--o| FINISHED_TOURS : "completes or skips AppTour"
```
