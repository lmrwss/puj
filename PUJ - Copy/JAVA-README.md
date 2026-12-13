# JeepSync - Java Swing version

Public Utility Jeepney Fare Calculation and Boundary-Based Management Platform,
built for the OOP101 final project. It works like the website: the same roles,
sidebar, fare matrix and reports.

## How to run

- **Double-click `run.bat`**. It compiles `src/` into `bin/` and starts the app.
  It needs a Java JDK 11 or newer (uses `JAVA_HOME`, or `java`/`javac` on the PATH).
- **Or in VS Code**: open this folder, open `src/jeepsync/Main.java`, click **Run**.
  `.vscode/settings.json` already adds the `lib` folder.

Accounts and records are saved in an **SQLite database**, `data/jeepsync.db`.
Nothing has to be installed: the database is one file, and its JDBC driver is
`lib/sqlite-jdbc-3.54.1.0.jar` (keep the `lib` folder with the project).
Delete the `data` folder to start over with no accounts.

If the driver is missing, JeepSync says so once and saves to text files in
`data/` instead. The first time the database opens, records already saved in
those text files are copied into it.

## Roles

| Role     | Sidebar |
|----------|---------|
| Commuter | Dashboard, Fare Calculator, Profile, About |
| Driver   | Dashboard, Fare Calculator, Trip Viewer, Expense Viewer, Report Viewer, Profile, About |
| Owner    | Dashboard, Fare Calculator, Report Viewer, Profile, About |
| Guest    | all seven; nothing is saved, and it is empty again after logging out |

- Each account sees only its own trips, expenses and reports.
- A driver picks their **Jeepney Owner** in the Report Viewer. That owner's boundary
  fee is used, and the owner sees one report per driver (one per jeepney).

## App tour

Like the website, the first time an account signs in, a short tour walks
through the pages of that role (`AppTour`, the main window's glass pane):

- A darker screen with a spotlight on one part of the page, a pointer, and a box
  with **Step X of Y**, a progress bar, **Previous**, **Next** and **Skip tour**.
- The number of steps: Commuter 7, Driver 12, Owner 10, Guest 12. The tour opens
  each page by itself.
- Keys: **Right** / **Enter** for the next step, **Left** for the previous one,
  **Esc** to skip. Skipping asks first.
- At the end: **You're all set!** with **Restart tour** and **Go to Dashboard**.
- It does not open after Create Account, after a failed sign-in, or once the
  account has finished or skipped it. A guest gets it in every guest session.
- **Profile → App Tour → Start the tour again** shows it again at any time.

## Email check and email code on Create Account

Like the website, the email box is checked while typing: an address that
already has an account, a misspelled provider ("gmial.com", with a click to fix
it), and Gmail's own rules (6 to 30 letters, numbers and periods).

Then, like the website, **Create Account** shows **Check your email** and emails a
6-digit code to the address (`EmailCode`, through Supabase Auth). The account is
saved only after the right code is typed (**Verify & Create Account**).
**Resend code** works again after 60 seconds, and **Use a different email** goes back
to the form. A new email on the **Profile** page is confirmed the same way, in a small
window (`NewEmailDialog`). Only the email address is sent; accounts stay in
`data/jeepsync.db`. Sign-up needs internet at that moment.

The Supabase project is set in `src/jeepsync/service/EmailCode.java`: `PROJECT_URL`
and `PUBLISHABLE_KEY` (the same public values as the website's `js/email-code.js`;
never the secret / service_role key). While they are empty, no code is asked for
and Create Account works as before. See `WEBSITE-README.md` for setting up the project.

## Packages

| Package              | What is in it |
|----------------------|---------------|
| `jeepsync`           | `Main` - starts the program |
| `jeepsync.model`     | `User` (abstract) and `Commuter`, `Driver`, `Owner`, `Guest`; `PersonName`; `TripRecord`, `Expense`, `Route`, `DailyReport`, `SavedReport`, `Jeepney`, `FinishedTour`; enums `PassengerType`, `SystemModule` |
| `jeepsync.service`   | `JeepSyncSystem`, `UserManager`, `RecordManager` (abstract parent of `TripManager` and `ExpenseManager`), `ReportViewer`, `ReportGenerator`, `RouteData`, `EmailCheck`, `EmailCode` |
| `jeepsync.data`      | `Storage` (interface) with `DatabaseStore` (SQLite through JDBC) and `TextFileStore` (text files); `Table` (the five tables and their SQL); `Storable` (interface) |
| `jeepsync.exception` | `InvalidInputException`, `AuthenticationException`, `AccessDeniedException`, `DataStorageException` |
| `jeepsync.ui`        | `LoginFrame`, `MainFrame` and one panel per page, plus the dialogs and shared parts (`Theme`, `PasswordRulesBox`, `EmailCodeBox`, `AppTour`) |
| `jeepsync.util`      | `Format`, `PasswordUtil` |

## Database (SQLite through JDBC)

| Table           | One row per | Key |
|-----------------|-------------|-----|
| `users`         | account (role, full name, email, password hash, owner, boundary fee, last name, first name, middle initial) | `username` |
| `trips`         | passenger trip of one account | `username` + `id` |
| `expenses`      | expense of one account | `username` + `reference_no` |
| `saved_reports` | daily report a driver saved | `id` |
| `finished_tours` | account that finished or skipped the app tour (and the date) | `username` |

With the text files instead, the tours are saved in `data/tours.txt`.

Create Account and Edit Profile ask for **Last Name**, **First Name** and an optional
**Middle Initial** (1 or 2 letters). `PersonName` keeps the three parts and builds the
full name shown everywhere else, e.g. "Juan D. Dela Cruz". A database from an older
version gets the `last_name`, `first_name` and `middle_initial` columns added when the
program starts (`ALTER TABLE`). Accounts saved before then only have a full name: it
is split when they load, and Edit Profile can correct it.

| Action in the app | SQL |
|---|---|
| Create account, record a trip or expense, save a report, finish or skip the app tour | `INSERT` |
| Sign in, open a page, owner reads a driver's records | `SELECT` |
| Edit profile, change password, set owner or fee, edit a trip or expense, re-save today's report | `UPDATE` |
| Delete a trip, expense or report; Clear All Trips; delete an account | `DELETE` |

All values go through `PreparedStatement` placeholders (`?`). The SQL of each
table is built in `Table`, and run in `DatabaseStore`.

## Where the OOP101 requirements are shown

| Requirement | Example in the code |
|---|---|
| Classes and objects, constructors, `this` | every model class; `this(...)` chaining in `Expense`, `Driver`, `Owner`, `TripRecord`, `TextFileStore` |
| Access modifiers, encapsulation | private fields with getters/setters in `User`, `TripRecord`, `Expense`; `DatabaseStore` keeps its connection details private |
| Inheritance | `Commuter`/`Driver`/`Owner`/`Guest` extend `User`; `TripManager`/`ExpenseManager` extend `RecordManager`; every page extends `BasePanel` |
| Polymorphism | `getRole()` and `getAllowedModules()` build the sidebar; the program saves through `Storage` without knowing if it is the database or the text files; `Table.USERS` overrides `toColumns`/`toFields`; `refresh()` on every page |
| Abstraction | abstract `User`, `RecordManager` and `BasePanel`; interfaces `Storage`, `Storable` and `Refreshable` |
| Generics | `RecordManager<T extends Storable>` keeps any kind of record (`TripRecord`, `Expense`) |
| No duplicated code | loading, saving and undo live once in `RecordManager`; all SQL is built once in `Table`; shared listeners in `Theme`; one `PasswordRulesBox` for both password forms |
| Method overloading | `Expense` constructors; `RouteData.calculateFare(...)`; `TripManager.search(...)`; `DailyReport.getPassengers(...)`; `Theme.card(...)` |
| Static and instance members | `JeepSyncSystem`, `RouteData`; id counters in `TripRecord` and `Expense` |
| Arrays and collections | `ArrayList` everywhere; `HashMap` in `UserManager` and `DailyReport`; `EnumMap` in `MainFrame`; column arrays in `Table` |
| Searching and sorting | `search(...)` and `sort(...)` in `TripManager` and `ExpenseManager` (`Comparator`, `Collections.sort`) |
| File reading and writing | `TextFileStore` (reads and writes the text files; copies them into the database on first start); CSV and report export |
| Database (optional part F) | `DatabaseStore`: JDBC connection, `CREATE TABLE`, `INSERT`, `SELECT`, `UPDATE`, `DELETE`, a transaction with `commit`/`rollback` when copying the text files in |
| Exception handling | custom exceptions; `try`/`catch`/`finally` in `TextFileStore` and `DatabaseStore.importFrom`; try-with-resources closes every JDBC connection; `SQLException` and `IOException` are wrapped in `DataStorageException`; `ClassNotFoundException` when the driver is missing; `throw`/`throws` in the services; `NumberFormatException` handled in `ExpenseManager.parseAmount` and `ReportViewer.parseFee` |
| Input validation | `UserManager.register`, `ExpenseManager.parseAmount`, `RouteData.getDistance` |

## Before submitting

Submit `src/`, `lib/`, `run.bat`, `.vscode/` and this file. `bin/` is rebuilt by
`run.bat`; `data/` holds the saved accounts (delete it for a clean start).
The original classes from before this version are kept outside the project, in
`../not-for-submission/java-original-backup/`.
