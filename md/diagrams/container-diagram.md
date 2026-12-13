# C4 Level 2 — Container Diagram (`JeepSync Desktop`)

> [!NOTE]
> **What is a C4 Container Diagram?**
> Zooming one level closer, a "container" in C4 means each runnable program or data store on the machine (not Docker!). For a desktop app, this shows the **Java JVM Desktop Process**, the **SQLite Database file**, the **Fallback/Export Text Files**, and the external services it talks to.

```mermaid
flowchart TB
    user["User (Commuter / Driver / Owner / Guest)"]

    subgraph host["User's Windows / Desktop Machine"]
        app["JeepSync Desktop App\n[Java 11+ / Compiled JDK 21, Java Swing]\nSingle JVM process running UI, business services,\nand JDBC / File I/O adapters"]

        db[("SQLite Database\n[data/jeepsync.db]\n5 tables: users, trips, expenses,\nsaved_reports, finished_tours")]

        txt[("Pipe-Delimited Text Files\n[data/*.txt]\nFallback storage & first-run migration source\n(users.txt, trips_<user>.txt, expenses_<user>.txt,\nreports.txt, tours.txt)")]

        exports[("User-Selected Export Files\n[*.csv / *.txt]\nExpense_Records.csv & JeepSync_Report_<date>.txt")]

        assets[("Static App Assets\n[icons/logo.png, lib/sqlite-jdbc-3.54.1.0.jar]")]
    end

    supabase(["Supabase Auth API\n[HTTPS REST: /auth/v1/otp & /auth/v1/verify]"])

    user -->|"Clicks buttons, fills forms, views tables"| app
    app -->|"Primary CRUD via PreparedStatement\n[JDBC: org.sqlite.JDBC]"| db
    app -.->|"Fallback CRUD if JDBC jar missing;\none-time transactional import if DB empty\n[UTF-8 FileInputStream / FileOutputStream]"| txt
    app -->|"Exports CSV & plain-text receipts\n[TextFileStore.writeTextFile]"| exports
    app -->|"Loads window/brand logo & JDBC driver"| assets
    app -.->|"Background daemon Thread sends/checks OTP\n[java.net.HttpURLConnection, 15s timeout]"| supabase
```

---

## Beginner Walkthrough (How the Pieces Run Together)

1. **Single JVM Desktop Process (`jeepsync.Main`)** (`CONFIRMED` — `run.bat:29`, `Main.java:21-48`):
   - Launched with `java -cp "bin;lib\*" jeepsync.Main`.
   - All Swing windows (`LoginFrame`, `MainFrame`, dialogs) run on the **Swing Event Dispatch Thread (EDT)**, while slow network OTP calls run on a background daemon `Thread` (`EmailCodeBox.inBackground()`, lines `320-346`) so the UI never freezes.
2. **Primary Data Store — `data/jeepsync.db` (SQLite 3)** (`CONFIRMED` — `JeepSyncSystem.java:36, 85-107`, `DatabaseStore.java:33-91`):
   - SQLite is an **embedded, serverless relational database**: the entire database lives in a single file (`data/jeepsync.db`), accessed through Xerial's `sqlite-jdbc-3.54.1.0.jar` (`org.sqlite.JDBC`). No separate MySQL/XAMPP server is required.
3. **Fallback & Migration Store — `data/*.txt`** (`CONFIRMED` — `TextFileStore.java:32-115`, `JeepSyncSystem.java:93-95`, `DatabaseStore.java:281-334`):
   - If `sqlite-jdbc-*.jar` is missing or `jeepsync.db` cannot open, `JeepSyncSystem.chooseStorage()` catches `DataStorageException` and transparently switches to `TextFileStore`, saving pipe-delimited (`|`) UTF-8 files so the application still runs.
   - Conversely, the very first time `DatabaseStore` opens an empty `jeepsync.db` (`SELECT COUNT(*) FROM users == 0`) and finds an existing `data/users.txt`, it runs `database.importFrom(files)` inside a single SQL transaction (`setAutoCommit(false)` -> `commit()` / `rollback()`) to migrate legacy text records into SQLite automatically.
4. **User Exports (`*.csv`, `*.txt`)** (`CONFIRMED` — `ExpenseManager.java:226-242`, `ReportGenerator.java:104-106`):
   - Drivers/Guests can export expenses to Excel-compatible `.csv` via `JFileChooser`, and Drivers/Owners/Guests can export formatted 41-column receipt reports to `.txt`.
