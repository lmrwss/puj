# 03 — System Architecture (Part C)

*(Pair this guide with the visual C4 diagrams in [system-context.md](./diagrams/system-context.md), [container-diagram.md](./diagrams/container-diagram.md), and [component-diagram.md](./diagrams/component-diagram.md).)*

---

## 1. Simple Explanation (Restaurant Analogy)
Think of JeepSync as a well-organized restaurant:
- **Presentation Layer (`jeepsync.ui`) — The Dining Room & Waiters:** Shows menus, buttons, and tables to the customer. Waiters take orders and display results, **never** cooking food or opening the freezer themselves.
- **Business Logic / Service Layer (`jeepsync.service`) — The Kitchen & Chefs:** Checks if an order is valid, computes the fare or boundary settlement, enforces role rules, and coordinates everything.
- **Data Access Layer (`jeepsync.data`) — The Pantry & Freezer:** Knows how to store and retrieve ingredients in either the SQLite database (`DatabaseStore`) or backup text files (`TextFileStore`).
- **Model Layer (`jeepsync.model`) — The Labeled Containers/Receipts:** Clean Java objects (`Driver`, `TripRecord`, `Expense`, `DailyReport`) passed between waiters, chefs, and the pantry.
- **Exceptions & Utilities (`jeepsync.exception`, `jeepsync.util`) — Safety Alarms & Measuring Tools:** Custom error signals (`InvalidInputException`, `DataStorageException`) and shared formatters/hashers (`Format`, `PasswordUtil`).

---

## 2. Technical Explanation
JeepSync uses a **Layered Monolithic Desktop Architecture** (`CONFIRMED`) organized into **7 Java packages (59 classes/interfaces/enums)** with **unidirectional downward layer dependencies**:

```mermaid
flowchart TD
    Main["Bootstrap Entry Point\njeepsync.Main (1 class)"]
    UI["Presentation Layer\njeepsync.ui (22 classes)\nSwing JFrames, BasePanels, JDialogs, AppTour, Theme"]
    Service["Business Logic / Service Layer\njeepsync.service (10 classes)\nJeepSyncSystem, UserManager, RecordManager -> TripManager/ExpenseManager,\nRouteData, ReportViewer, ReportGenerator, EmailCheck, EmailCode"]
    Data["Data Access Layer\njeepsync.data (5 classes)\nStorage, Storable, Table, DatabaseStore, TextFileStore"]

    Model["Domain Model Layer\njeepsync.model (15 classes)\nUser subclasses, TripRecord, Expense, DailyReport, SavedReport, Route, Enums"]
    Util["Utility Helpers\njeepsync.util (2 classes)\nFormat, PasswordUtil"]
    Exc["Exception Hierarchy\njeepsync.exception (4 classes)\nInvalidInput, Authentication, DataStorage, AccessDenied"]

    Main --> UI
    Main --> Service
    UI --> Service
    Service --> Data

    UI -.-> Model
    UI -.-> Util
    UI -.-> Exc
    Service -.-> Model
    Service -.-> Util
    Service -.-> Exc
    Model -.-> Data
    Data -.-> Exc
```

*(Note why `Model -.-> Data` has a light arrow: 6 model classes implement the 1-method `jeepsync.data.Storable` interface [`String[] toFields()`], while `jeepsync.data` itself never imports `jeepsync.model`!)*

---

## 3. Layer-by-Layer Breakdown (`CONFIRMED`)

### 1. Application Entry Point — `jeepsync` (1 file)
- [Main.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/Main.java): Contains `public static void main(String[] args)`. Schedules startup on Swing's Event Dispatch Thread (`SwingUtilities.invokeLater`), installs the global UI theme (`Theme.install()`), initializes storage and data (`JeepSyncSystem.start()`), displays any startup warning/fallback dialog, and opens `LoginFrame`.

### 2. Presentation Layer — `jeepsync.ui` (22 files)
- **Top-Level Windows (`JFrame`):** [LoginFrame.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/ui/LoginFrame.java) (Welcome, Sign In, Create Account, Email OTP step) and [MainFrame.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/ui/MainFrame.java) (left role-filtered sidebar + right `CardLayout` content area).
- **Page Base & 7 Module Screens (`BasePanel` subclasses):** [BasePanel.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/ui/BasePanel.java) (implements `Refreshable` and `Scrollable`) extended by `DashboardPanel`, `FareCalculatorPanel`, `TripViewerPanel`, `ExpenseViewerPanel`, `ReportViewerPanel`, `ProfilePanel`, and `AboutPanel`.
- **Modal Dialogs (`JDialog`):** `TripDialog` (edit trip), `ExpenseDialog` (add/edit expense), `ReportDialog` (view/export receipt), `NewEmailDialog` (confirm changed email via OTP).
- **Shared UI Components & Design System:** `Theme` (colors, fonts, component factories, table cell renderers), `StackPanel` (full-width vertical `GridBagLayout` stack), `ReadOnlyTableModel`, `Avatar`, `PasswordRulesBox`, `EmailCodeBox`, `Refreshable`, and `AppTour` (custom glass-pane spotlight tutorial).

### 3. Business Logic / Service Layer — `jeepsync.service` (10 files)
- [JeepSyncSystem.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/service/JeepSyncSystem.java): Static **System Facade** holding the active `Storage`, `UserManager`, signed-in `currentUser`, active `TripManager` and `ExpenseManager`, shared `SAVED_REPORTS` list, and `FINISHED_TOURS` map.
- [UserManager.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/service/UserManager.java): Account loading, registration validation, login authentication, profile/password updates, owner-driver queries (`getOwners()`, `getDriversOf()`), and account removal.
- [RecordManager.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/service/RecordManager.java): Abstract generic base class `RecordManager<T extends Storable>` providing load, insert, replace, delete, delete-all, guest temporary mode (`storage == null`), and automatic in-memory rollback if storage throws `DataStorageException`.
- [TripManager.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/service/TripManager.java) & [ExpenseManager.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/service/ExpenseManager.java): Concrete subclasses of `RecordManager` adding validation, totals, linear search, `Comparator` sorting, and CSV export.
- [RouteData.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/service/RouteData.java): Static repository of the 18 Tanauan–Lipa stops and 0–17 km regular/discounted fare matrix.
- [ReportViewer.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/service/ReportViewer.java) & [ReportGenerator.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/service/ReportGenerator.java): Role-aware boundary fee rules, single-jeepney and combined fleet `DailyReport` construction, `SavedReport` submission/deletion, and 41-character plain-text receipt generation.
- [EmailCheck.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/service/EmailCheck.java) & [EmailCode.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/service/EmailCode.java): Domain typo detection (Damerau-Levenshtein), Gmail username rule checks, and HTTPS Supabase OTP client.

### 4. Data Access Layer — `jeepsync.data` (5 files)
- [Storage.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/data/Storage.java): Persistence strategy interface (`describe`, `readAll`, `insert`, `update`, `delete`, `deleteAll`).
- [Storable.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/data/Storable.java): Record serialization contract (`String[] toFields()`).
- [Table.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/data/Table.java): Metadata-driven schema enum (`USERS`, `TRIPS`, `EXPENSES`, `SAVED_REPORTS`, `FINISHED_TOURS`) generating all parameterized DDL/DML SQL strings and handling column-to-field mapping.
- [DatabaseStore.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/data/DatabaseStore.java): SQLite JDBC implementation of `Storage`.
- [TextFileStore.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/data/TextFileStore.java): UTF-8 pipe-delimited (`|`) file implementation of `Storage` plus static `writeTextFile()`.

### 5. Domain Model Layer — `jeepsync.model` (15 files)
- **User Hierarchy:** `User` (abstract) $\rightarrow$ `Commuter`, `Driver`, `Owner`, `Guest`, plus immutable value object `PersonName`.
- **Operational Entities:** `Route`, `TripRecord`, `Expense`, `Jeepney`, `DailyReport`, `SavedReport`, `FinishedTour`.
- **Domain Enums:** `PassengerType` (`REGULAR`, `STUDENT`, `SENIOR_CITIZEN`, `PWD`) and `SystemModule` (the 7 sidebar modules).

### 6. Utilities & Exceptions — `jeepsync.util` (2) & `jeepsync.exception` (4)
- `Format` (money `₱1,234.50`, dates `November 18, 2026`, plurals) and `PasswordUtil` (5 complexity rules + SHA-256 hash).
- Checked exceptions `InvalidInputException`, `AuthenticationException`, `DataStorageException` (extend `Exception`) and unchecked `AccessDeniedException` (extends `RuntimeException`).

---

## 4. Design Patterns Present in JeepSync (`CONFIRMED`)
You don't need fancy buzzwords, but if a panelist asks about design patterns, JeepSync genuinely uses four clean ones:
1. **Strategy Pattern:** `Storage` interface with interchangeable runtime strategies `DatabaseStore` and `TextFileStore`, chosen at startup by `JeepSyncSystem.chooseStorage()`.
2. **Facade Pattern:** `JeepSyncSystem` provides a single static entry point coordinating storage, session lifecycle, account cascade deletion, tours, and saved reports.
3. **Template Method Pattern:** `RecordManager<T>` defines the skeleton of `load()`, `addRecord()`, `replaceRecord()`, `removeRecord()`, while subclasses `TripManager` and `ExpenseManager` supply `table()` and `parse(String[] fields)`.
4. **Factory / Static Helper Methods:** `Theme.primaryButton()`, `Theme.card()`, `EmailCheck.of()`, `PersonName.fromFullName()`, and `UserManager.createUser()`.

---

## 5. Defense Relevance & Knowledge Check

### Why the Panel Asks About This
**System Design & Code Quality** is worth **20 points** on the project rubric (10 pts on the defense rubric). Explaining *separation of concerns* proves you didn't write "spaghetti code" putting SQL queries inside button `ActionListener`s.

### Knowledge Check
1. If you wanted to switch JeepSync from **SQLite** to **MySQL** tomorrow, which package(s) would you modify, and why wouldn't you need to edit `TripViewerPanel` or `TripManager`?
2. Why are `InvalidInputException`, `AuthenticationException`, and `DataStorageException` **checked** (`extends Exception`), while `AccessDeniedException` is **unchecked** (`extends RuntimeException`)?
3. Trace which packages are touched in order when a driver clicks **Record Trip** in `TripViewerPanel`.
