# 18 — Final Presentation & Live Demonstration Guide (Section 12)

Designed directly for your **Batangas State University — JPLPC Malvar Campus (CICS) OOP 101 Final Defense** (*10 pts Presentation & Demo + 20 pts Individual Q&A + 70 pts Group Score*).

---

## 0. Pre-Demo Checklist (15 Minutes Before Your Slot!)

- [ ] **Pre-create 3 clean demo accounts while connected to internet** (so live sign-in works instantaneously even if classroom Wi-Fi drops!):
  1. **Owner account:** e.g., `@maria_owner` (set boundary fee to `₱1,000.00`).
  2. **Driver account:** e.g., `@juan_driver` (linked to `@maria_owner`, with 3–4 sample trips and 1 diesel expense ready, or record them live!).
  3. **Commuter account:** e.g., `@ana_commuter`.
- [ ] Verify `lib/sqlite-jdbc-3.54.1.0.jar` and `icons/logo.png` are in place next to `run.bat`.
- [ ] Have VS Code open in the background with **The Spine** files (`Main.java`, `User.java`, `RecordManager.java`, `Storage.java`, `DatabaseStore.java`, `RouteData.java`, `DailyReport.java`) ready in tabs so you can jump to any code line in 2 seconds when asked!

---

## 1. Natural Opening System Introduction (30–45 seconds)

> "Good morning/afternoon to our respected panelists. We are presenting **JeepSync**—a **Public Utility Jeepney Fare Calculation and Boundary-Based Management Platform** developed as a modular **Java Swing desktop application** for OOP 101.
>
> Right outside our campus along the **Tanauan–Lipa highway**, commuters, jeepney drivers, and jeepney owners deal with three daily challenges: checking accurate LTFRB distance and discounted fares across 18 route stops, tracking passenger collections and fuel expenses during a shift, and computing the daily **boundary settlement** between driver and owner. JeepSync brings all three roles together into one object-oriented desktop system."

---

## 2. Concise System Overview Presentation (45 seconds)

> "JeepSync serves **four user roles** across **seven modules**:
> - **Commuters** check the reversible 18-stop Tanauan–Lipa **Route Fare Matrix** on the Dashboard and compute exact Regular or Student/Senior/PWD fares in the **Fare Calculator**.
> - **Drivers** access all seven modules—recording passenger trips in **Trip Viewer**, logging operational costs and exporting CSVs in **Expense Viewer**, linking to their jeepney owner, and submitting daily receipts in **Report Viewer**.
> - **Jeepney Owners** set their fixed daily **boundary fee** and monitor both per-jeepney and combined fleet settlement reports across every driver linked to them.
> - **Guest Users** can test all seven modules in a temporary in-memory session that leaves the database completely untouched and resets upon logout."

---

## 3. Desktop Application Architecture Explanation (60 seconds)

> "Architecturally, we organized **59 Java classes across seven packages** using strict separation of concerns:
> - **Presentation (`jeepsync.ui`):** 22 Java Swing classes—`LoginFrame`, `MainFrame` using `CardLayout` and `EnumMap`, seven module panels extending abstract `BasePanel`, modal `JDialog`s, and a custom glass-pane `AppTour`. Zero SQL exists in any UI class.
> - **Business Logic (`jeepsync.service`):** 10 service classes—`JeepSyncSystem` as our system facade, `UserManager` indexing accounts in both an `ArrayList` and a `HashMap`, generic `RecordManager<T extends Storable>` shared by `TripManager` and `ExpenseManager`, `RouteData`, `ReportViewer`, `ReportGenerator`, plus `EmailCheck` and `EmailCode`.
> - **Data Persistence (`jeepsync.data`):** Abstracted behind the `Storage` and `Storable` interfaces, backed primarily by an embedded **SQLite database (`data/jeepsync.db`) through JDBC `PreparedStatement`s** in `DatabaseStore`, with automatic fallback to UTF-8 pipe-delimited files in `TextFileStore` if the JDBC driver is unavailable.
> - **Shared Packages (`model`, `exception`, `util`):** Hold our `User` inheritance tree, domain models, four custom exceptions, money/date formatting, and SHA-256 password hashing."

---

## 4. Guided Step-by-Step Live Desktop Walkthrough (4–5 minutes)

Follow this smooth, logical flow so the panel sees **all 10 items required by Section J (Final Demonstration)** of your OOP 101 guidelines:

1. **Welcome, Validation & Authentication (`LoginFrame` — 45s):**
   - Click **Create Account** briefly to demonstrate **input validation & exception handling**: type a weak password (show `PasswordRulesBox` turning rules green live) and type `juan@gmial.com` (show `EmailCheck`'s live *"Did you mean juan@gmail.com?"* suggestion), and mention 6-digit email OTP verification via `EmailCode`.
   - Switch to **Sign In** and log in as **Driver `@juan_driver`**. *(If `AppTour` appears on a fresh account, briefly show 1–2 spotlight steps so the panel sees the custom `Graphics2D` glass pane, then skip or jump to Dashboard.)*
2. **Dashboard & Fare Calculator (45s):**
   - Toggle **Route Direction** (`Lipa → Tanauan` and `Tanauan → Lipa`) on `DashboardPanel`.
   - Open **Fare Calculator**: compute `Tanauan → Malvar Poblacion` (`4 km`) for a **Student** (`₱11.25` vs `₱14.00` regular), explaining how `RouteData` uses index subtraction `Math.abs(to - from)`.
3. **Trip Viewer — CRUD, Search & Route-Order Sorting (60s):**
   - Record two passenger trips (notice live fare preview updating automatically).
   - Try clicking **Record Trip** with an empty dropdown to show `InvalidInputException` feedback.
   - Filter by `Student`, type `"Malvar"` in **Search**, switch **Sort By** between `From (matrix order)` and `Fare: high to low`, and double-click a row to edit it in `TripDialog`.
4. **Expense Viewer & CSV Export (45s):**
   - Click **`+ Add Expense`**: first enter `-50` or `"abc"` to show `ExpenseManager.parseAmount()` validation, then save `"Diesel refill"` (`Cash`, `₱450.00` $\rightarrow$ `EXP-0001`). Mention **Export CSV** for Excel reporting.
5. **Driver Report Viewer & Boundary Settlement (45s):**
   - Open **Report Viewer**: point out `@maria_owner` selected under **Jeepney Owner**, notice the boundary fee box is read-only for the driver because the owner controls it, walk through `Total Collection - Operational Expenses = Net Collection - Boundary Fee = Driver Income` (`SETTLED` vs `UNSETTLED`), open **View Receipt** (`ReportDialog`), and click **Save Today's Report** (`JS-YYYYMMDD-XXXX`).
6. **Owner Fleet View (`@maria_owner` — 45s):**
   - Click **Logout**, sign in as **Owner `@maria_owner`** (notice sidebar automatically shrinks to 5 modules via `Owner.getAllowedModules()`!).
   - Open **Report Viewer**: show `@juan_driver`'s jeepney row, update the **Fixed Daily Boundary Fee** (e.g., `₱1,000` $\rightarrow$ `₱1,100`) to show live recalculation, and open `@juan_driver`'s submitted `SavedReport`!

---

## 5. Important Technical Explanations (Keep Ready During Demo)

- **Why All 4 OOP Pillars Work Together:**
  - *Encapsulation:* Immutable `PersonName`, private `User` fields, `Collections.unmodifiableList` on `DailyReport` and `RecordManager`.
  - *Inheritance:* `User` $\rightarrow$ 4 roles; `RecordManager<T>` $\rightarrow$ `TripManager` & `ExpenseManager`; `BasePanel` $\rightarrow$ 7 screens.
  - *Abstraction:* `Storage`, `Storable`, `Refreshable` interfaces + 3 abstract base classes.
  - *Polymorphism:* `user.getAllowedModules()`, `storage.insert(...)`, `panel.refresh()`, and `Table.USERS` overriding `toColumns()`/`toFields()`.
- **How Data Integrity Is Protected:** Every in-memory write in `RecordManager`, `UserManager`, and `ReportViewer` wraps `storage` calls in `try-catch (DataStorageException)` and rolls back the in-memory object/list if the SQLite write fails.

---

## 6. Realistic Anticipated Panel Q&A Exchange (Quick Rehearsal)

- **Panelist:** *"Show me in your code where JDBC prevents SQL injection and how you close database connections."*
  - **You:** *(Open `DatabaseStore.java` lines `147–168` and `195–206`)* "Right here in `DatabaseStore`, every connection and `PreparedStatement` is opened inside a Java `try-with-resources` block so it closes automatically even if an exception is thrown. The SQL string from `Table.java` uses `?` placeholders, and `bindValue()` on line 377 binds typed parameters with `setLong`, `setDouble`, and `setString`."
- **Panelist:** *"What happens if I delete `sqlite-jdbc-3.54.1.0.jar` from `lib/` right now and run your app?"*
  - **You:** *(Open `JeepSyncSystem.java` lines `85–107`)* "`DatabaseStore.open()` throws `DataStorageException` when `Class.forName(\"org.sqlite.JDBC\")` fails. `JeepSyncSystem.chooseStorage()` catches it and returns `TextFileStore` instead, showing one informational dialog at startup and saving every record to UTF-8 pipe-delimited `.txt` files so the app never crashes."
- **Panelist:** *"Is your SHA-256 password hashing ready for a commercial banking app?"*
  - **You:** "For our local OOP 101 desktop scope, `PasswordUtil.hash()` ensures plain-text passwords are never stored in `jeepsync.db`, paired with our 5-rule password complexity check. However, single-pass SHA-256 has no per-user salt and no key stretching, so for production deployment we would upgrade `PasswordUtil` to salted `PBKDF2WithHmacSHA256` or `bcrypt`."

---

## 7. Concise Closing Statement + Future Direction Teaser (20 seconds)

> "To wrap up, developing **JeepSync** allowed us to apply core Object-Oriented Programming principles—encapsulation, inheritance, abstraction, polymorphism, generics, collections, custom exception handling, Java Swing event-driven design, and SQLite JDBC persistence—to solve a practical transportation and boundary-management problem right here along the Tanauan–Lipa route.
>
> Beyond the desktop application, JeepSync is also being developed with a web-based direction to extend its accessibility and potential reach.
>
> Thank you very much, and we are now ready for your questions."
