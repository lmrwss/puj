# C4 Level 3 — Component & Package Architecture Diagram (`jeepsync.*`)

> [!NOTE]
> **What is a Component / Package Diagram?**
> Now we open the `JeepSync Desktop App` box and look at how the **59 Java files** are organized into **7 packages** across **3 horizontal layers** (Presentation, Business/Service, Data Access) plus **3 shared cross-cutting packages** (Model, Exception, Utility).

```mermaid
flowchart TB
    subgraph entry["Application Bootstrap (jeepsync)"]
        main["Main.java\nBootstraps EDT, Theme,\nJeepSyncSystem, LoginFrame"]
    end

    subgraph ui["Presentation Layer (jeepsync.ui — 22 classes)"]
        frames["Windows & Navigation\nLoginFrame, MainFrame (CardLayout),\nAppTour (Glass Pane)"]
        panels["7 Role-Aware Module Panels\nBasePanel -> DashboardPanel, FareCalculatorPanel,\nTripViewerPanel, ExpenseViewerPanel,\nReportViewerPanel, ProfilePanel, AboutPanel"]
        dialogs["Modal Dialogs & Shared Widgets\nTripDialog, ExpenseDialog, ReportDialog,\nNewEmailDialog, EmailCodeBox, PasswordRulesBox,\nTheme, StackPanel, Avatar, ReadOnlyTableModel, Refreshable"]
    end

    subgraph service["Business Logic / Service Layer (jeepsync.service — 10 classes)"]
        sys["JeepSyncSystem\nStatic System Facade & Session State"]
        usermgr["UserManager\nAuth, Registration, Profile, Owner-Driver Links"]
        recmgr["RecordManager<T extends Storable>\nAbstract Generic CRUD + Rollback Buffer\n-> TripManager, ExpenseManager"]
        rep["ReportViewer & ReportGenerator\nRole-Based DailyReport Builder, SavedReport Lifecycle,\nBoundary Fee Rules & 41-Col Receipt Formatter"]
        routedata["RouteData\n18-Stop Tanauan-Lipa Matrix & Fare Lookup"]
        email["EmailCheck & EmailCode\nTypo/Gmail Validation & Supabase HTTPS OTP"]
    end

    subgraph data["Data Access Layer (jeepsync.data — 5 classes)"]
        storage["Storage (Interface) & Storable (Interface)"]
        table["Table (Enum)\nSchema Metadata & Parameterized SQL Builder\n(USERS, TRIPS, EXPENSES, SAVED_REPORTS, FINISHED_TOURS)"]
        dbstore["DatabaseStore\nSQLite JDBC CRUD, Auto-Migration & Import Transaction"]
        txtstore["TextFileStore\nUTF-8 Pipe-Delimited CRUD & Export Writer"]
    end

    subgraph shared["Shared Domain & Cross-Cutting Packages (21 classes)"]
        model["jeepsync.model (15)\nUser -> Commuter, Driver, Owner, Guest\nPersonName, Route, PassengerType, SystemModule,\nTripRecord, Expense, DailyReport, SavedReport,\nJeepney, FinishedTour"]
        exc["jeepsync.exception (4)\nInvalidInputException, AuthenticationException,\nDataStorageException, AccessDeniedException"]
        util["jeepsync.util (2)\nFormat (Peso/Dates), PasswordUtil (Rules/SHA-256)"]
    end

    main --> frames
    main --> sys
    main --> dialogs

    frames --> panels
    panels --> dialogs
    frames --> sys
    panels --> sys
    panels --> usermgr
    panels --> recmgr
    panels --> rep
    panels --> routedata
    dialogs --> email

    sys --> usermgr
    sys --> recmgr
    sys --> email
    sys --> storage
    usermgr --> email
    usermgr --> storage
    recmgr --> routedata
    recmgr --> storage
    recmgr --> txtstore
    rep --> sys
    rep --> txtstore

    dbstore ..|> storage
    txtstore ..|> storage
    dbstore --> table
    txtstore --> table

    ui --> shared
    service --> shared
    data --> exc
```

---

## Package Dependency Rules (Why This Layering Scores High on OOP Rubrics)

1. **Strict Downward Layer Flow (`ui -> service -> data`)** (`CONFIRMED` across all 59 `.java` imports):
   - **`jeepsync.ui` NEVER imports `java.sql.*`, `DatabaseStore`, `TextFileStore`, `Storage`, or `Table`!** Not a single Swing panel or dialog writes SQL or touches files directly; every user action goes through `jeepsync.service`.
   - **`jeepsync.data` NEVER imports `jeepsync.ui`, `jeepsync.service`, or even `jeepsync.model`!** Look closely at `jeepsync.data`: because `Storage` accepts the `Storable` interface (`String[] toFields()`), `jeepsync.data` only depends on `jeepsync.exception.DataStorageException`! That means the persistence engine is 100% decoupled from business models and UI.
   - **`jeepsync.model` NEVER imports `jeepsync.ui` or `jeepsync.service`!** Models only reference `jeepsync.data.Storable` (to serialize their fields) and `jeepsync.util.Format` (in `Expense.getDateText()`).
2. **One Small Cross-Layer Helper Link to Know About:**
   - `ExpenseManager.exportToCsv()` (`ExpenseManager.java:241`) and `ReportGenerator.exportToFile()` (`ReportGenerator.java:105`) call the static utility method `TextFileStore.writeTextFile(file, text)` to write user-chosen `.csv` and `.txt` export files in UTF-8. For all database/record persistence, services talk exclusively to the `Storage` interface.
