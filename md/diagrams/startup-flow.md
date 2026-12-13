# Execution Flow — Application Startup & Storage Initialization

> [!NOTE]
> **Static Source Model (`CONFIRMED`)**
> Traced directly from `run.bat:25-29` -> `Main.java:21-48` -> `Theme.java:105-141` -> `JeepSyncSystem.java:70-107` -> `DatabaseStore.java:64-134, 281-334` -> `LoginFrame.java:94-122`.

```mermaid
sequenceDiagram
    actor OS as User / run.bat
    participant Main as Main.main()
    participant EDT as Swing EDT
    participant Theme as Theme.install()
    participant Sys as JeepSyncSystem.start()
    participant DB as DatabaseStore
    participant Txt as TextFileStore
    participant UM as UserManager
    participant LF as LoginFrame

    OS->>Main: java -cp "bin;lib/*" jeepsync.Main
    Main->>EDT: SwingUtilities.invokeLater(lambda)
    activate EDT

    EDT->>Theme: install()
    Note right of Theme: CrossPlatformLookAndFeel,\nSegoe UI / Poppins / Arial 14pt,\nChecks font.canDisplay('₱') -> Format.setCurrencySymbol

    EDT->>Sys: start()
    activate Sys
    Sys->>Txt: new TextFileStore("data")
    Sys->>DB: new DatabaseStore("data/jeepsync.db")
    Sys->>DB: open()

    alt SQLite JDBC jar found & DB opens
        DB->>DB: Class.forName("org.sqlite.JDBC")
        DB->>DB: mkdirs("data") if missing
        loop For each Table in Table.values() (5 tables)
            DB->>DB: CREATE TABLE IF NOT EXISTS ...
            DB->>DB: PRAGMA table_info(...) + ALTER TABLE ADD COLUMN if missing
        end
        Sys->>DB: isEmpty() [SELECT COUNT(*) FROM users]
        alt users count == 0 AND data/users.txt exists
            Sys->>DB: importFrom(TextFileStore)
            Note right of DB: Single SQL transaction:\nsetAutoCommit(false) -> copy users,\ntrips, expenses, reports, tours -> commit()
        end
        Sys-->>Sys: storage = database, storageNotice = ""
    else ClassNotFoundException or SQLException
        DB-->>Sys: throws DataStorageException
        Sys-->>Sys: storage = files (TextFileStore),\nstorageNotice = "<reason> Records are saved in text files instead."
    end

    Sys->>UM: new UserManager(storage)
    Sys->>UM: load() [reads Table.USERS into ArrayList + HashMap]
    Sys->>Sys: loadSavedReports() [reads Table.SAVED_REPORTS]
    Sys->>Sys: loadFinishedTours() [reads Table.FINISHED_TOURS]
    deactivate Sys

    opt DataStorageException thrown during load()
        EDT->>EDT: JOptionPane WARNING ("Could not load saved data")
    end

    opt !JeepSyncSystem.getStorageNotice().isEmpty()
        EDT->>EDT: JOptionPane INFO ("Saving to text files")
    end

    EDT->>LF: new LoginFrame().setVisible(true)
    Note right of LF: Builds welcomeBox, signInBox,\nregisterBox, codeBox;\nstarts on showWelcome()
    deactivate EDT
```

---

## Beginner Walkthrough of Every Startup Step

1. **Why `SwingUtilities.invokeLater(...)`?** (`Main.java:24`)
   - Java Swing components are **not thread-safe**. Running initialization inside `SwingUtilities.invokeLater` schedules all UI creation on Swing's dedicated **Event Dispatch Thread (EDT)**, preventing visual glitches or race conditions.
2. **Why `Theme.install()` runs BEFORE `new LoginFrame()`?** (`Main.java:26`, `Theme.java:105-141`)
   - `UIManager` defaults (cross-platform Look & Feel, white panel backgrounds, 14pt base font across 15 component keys) only apply cleanly if installed *before* Swing instantiates any `JFrame` or `JButton`. It also checks `base.canDisplay('\u20B1')` so machines without the `₱` glyph automatically display `"PHP "` instead of a broken square box!
3. **Smart Storage Fallback + Schema Evolution + First-Run Import** (`JeepSyncSystem.java:85-107`, `DatabaseStore.java:64-116`):
   - `DatabaseStore.open()` checks for `org.sqlite.JDBC`, ensures all 5 tables exist, and inspects `PRAGMA table_info(...)` to auto-run `ALTER TABLE ... ADD COLUMN` if an older database lacks newer columns like `last_name`, `first_name`, `middle_initial`.
   - If the database is brand new (`0` users) and `data/users.txt` exists from an earlier console/file-based version, `importFrom(files)` migrates everything inside one atomic transaction.
   - If the JDBC `.jar` was deleted from `lib/`, `chooseStorage()` catches `DataStorageException` and returns `TextFileStore` so the student's demo **still works** during defense!
