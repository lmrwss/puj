# 15 — Master Defense Question Bank (Levels 1–4)

Every question below includes:
- **What the panel is testing**
- **Natural, technically accurate model answer** *(spoken like a confident 2nd-year BSIT developer, not a robot)*
- **Source files & methods**
- **Likely follow-up question**
- **Common incorrect answers to avoid**

---

## LEVEL 1 — Basic Questions (System Purpose & Core Tech)

### Q1.1 — What is JeepSync, and what real-world problem does it solve?
- **What the panel is testing:** Clear understanding of system purpose and target users (OOP 101 Requirement A.1).
- **Model answer:**
  > "JeepSync is a Java Swing desktop application built for commuters, jeepney drivers, and jeepney owners along the 17-kilometer Tanauan–Lipa route. It solves three everyday problems: first, fare confusion by computing exact LTFRB distance fares and 20% discounts for students, seniors, and PWDs; second, manual shift bookkeeping by letting drivers record passenger trips and fuel or repair expenses; and third, boundary settlement by automatically calculating net collection, the owner's fixed daily boundary fee, driver take-home income, or any shortfall."
- **Source files:** [Main.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/Main.java#L11-L17), [AboutPanel.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/ui/AboutPanel.java#L51-L63), [DailyReport.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/model/DailyReport.java#L163-L186).
- **Follow-up:** *"Why focus specifically on the Tanauan–Lipa route?"* (Local route right outside BatStateU Malvar with an official 18-stop LTFRB kilometer matrix in `RouteData.STOPS`.)
- **Avoid saying:** *"It tracks jeepneys in real time using GPS."* (`NOT FOUND` — JeepSync uses a fixed kilometer stop array, not GPS!)

### Q1.2 — Why did you use Java and Java Swing for this application?
- **What the panel is testing:** Alignment with OOP 101 course objectives and basic platform knowledge.
- **Model answer:**
  > "Java is strongly typed and object-oriented from the ground up, which let us organize JeepSync cleanly using abstract classes, interfaces, generics, collections, and checked exceptions across seven packages. We used Java Swing (`javax.swing.*`) because it ships directly inside the standard JDK with zero extra UI downloads, runs offline on any lab PC, and gives us full control over layouts like `CardLayout` and custom 2D painting for user avatars and the interactive App Tour."
- **Source files:** [Main.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/Main.java), [Theme.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/ui/Theme.java), [MainFrame.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/ui/MainFrame.java).
- **Follow-up:** *"Which Java version does your project require?"* (`run.bat` specifies JDK 11 or newer; our compiled `bin/Main.class` is major version 65 / JDK 21, while the syntax stays Java 8+ compatible.)
- **Avoid saying:** *"We used JavaFX or NetBeans GUI Builder `.form` files."* (100% hand-coded Swing!)

### Q1.3 — What is SQLite, and how is it used in JeepSync?
- **What the panel is testing:** Basic database literacy (Requirement F).
- **Model answer:**
  > "SQLite is an embedded relational SQL database that stores all tables inside a single local file—`data/jeepsync.db`—instead of needing a separate database server like MySQL or XAMPP. JeepSync connects to it through JDBC using the `sqlite-jdbc-3.54.1.0.jar` driver in our `lib` folder and stores five tables: `users`, `trips`, `expenses`, `saved_reports`, and `finished_tours`."
- **Source files:** [DatabaseStore.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/data/DatabaseStore.java#L33-L91), [Table.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/data/Table.java#L17-L128).
- **Follow-up:** *"Where do you write the SQL queries?"* (Generated from column metadata in the `Table` enum and executed with `PreparedStatement` in `DatabaseStore`.)
- **Avoid saying:** *"SQLite is a text file, not a real SQL database."* (It IS a real ACID relational SQL engine; `TextFileStore` is the separate pipe-delimited `.txt` fallback!)

### Q1.4 — What are the main modules of JeepSync, and who can use each one?
- **What the panel is testing:** System scope and role mapping.
- **Model answer:**
  > "There are seven modules listed in our `SystemModule` enum: `Dashboard`, `Fare Calculator`, `Trip Viewer`, `Expense Viewer`, `Report Viewer`, `Profile`, and `About`. Commuters get four (`Dashboard`, `Fare Calculator`, `Profile`, `About`); Owners get those four plus `Report Viewer` (five total); Drivers get all seven; and Guests can try all seven in memory, with everything cleared when they log out."
- **Source files:** [SystemModule.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/model/SystemModule.java), `Commuter.java`, `Driver.java`, `Owner.java`, `Guest.java`.
- **Follow-up:** *"Why doesn't an Owner have Trip Viewer or Expense Viewer?"* (Drivers record individual rides and expenses on the road; Owners audit the aggregated per-jeepney and combined figures in `Report Viewer`.)
- **Avoid saying:** *"Every role sees the same sidebar, we just disable buttons."* (False — disallowed buttons and panels aren't even added to `MainFrame`!)

---

## LEVEL 2 — Intermediate Questions (Architecture, OOP & Workflows)

### Q2.1 — Explain JeepSync's package architecture and how layers communicate.
- **What the panel is testing:** Modularity and separation of responsibilities (20 pts System Design).
- **Model answer:**
  > "We divided the 59 classes into three main layers plus shared domain packages. `jeepsync.ui` handles Swing windows, panels, and user events. When a user clicks a button, the UI calls `jeepsync.service`—classes like `UserManager`, `TripManager`, `ExpenseManager`, or `ReportViewer`—which validate input and run business calculations. Those services persist data through the `Storage` interface in `jeepsync.data` (`DatabaseStore` or `TextFileStore`). Shared data structures live in `jeepsync.model`, custom errors in `jeepsync.exception`, and formatting/hashing helpers in `jeepsync.util`. UI classes never write SQL or touch files directly."
- **Source files:** `Main.java`, `jeepsync.ui.*`, `jeepsync.service.*`, `jeepsync.data.*`.
- **Follow-up:** *"Does `jeepsync.data` import `jeepsync.model`?"* (No! `jeepsync.data` only knows the `Storable` interface and `String[]` arrays, keeping persistence decoupled from models.)
- **Avoid saying:** *"JeepSync uses Spring MVC / REST controllers."* (It's a layered desktop app, not a web server!)

### Q2.2 — Walk us through how authentication and registration work in code.
- **What the panel is testing:** Control-flow understanding across UI, validation, hashing, OTP, and DB.
- **Model answer:**
  > "For registration, `LoginFrame.register()` calls `UserManager.checkNewAccount()`, which validates the structured `PersonName`, checks email format, uniqueness, domain typos via `EmailCheck`, and Gmail rules, validates the username regex, and checks all five password rules in `PasswordUtil.validate()`. Next, `EmailCodeBox` spawns a background thread calling `EmailCode.send()` to send a 6-digit OTP via Supabase Auth over HTTPS. Once `EmailCode.check()` confirms the code, `UserManager.register()` hashes the password with SHA-256, instantiates `Commuter`, `Driver`, or `Owner`, stores it in an `ArrayList` and lowercase `HashMap`, and inserts it into the `users` table. For sign-in, `UserManager.login()` looks up the lowercase username in the `HashMap` in $O(1)$ time, hashes the typed password with `PasswordUtil.hash()`, and compares the two 64-character hex hashes."
- **Source files:** [LoginFrame.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/ui/LoginFrame.java#L220-L234,L429-L500), [UserManager.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/service/UserManager.java#L163-L256), [EmailCode.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/service/EmailCode.java#L172-L249).
- **Follow-up:** *"What happens if inserting the new user into SQLite fails after the OTP was confirmed?"* (`UserManager.register()` catches `DataStorageException`, calls `forget(account)` to remove it from the `ArrayList` and `HashMap`, and shows the error so memory and disk stay consistent!)
- **Avoid saying:** *"We decrypt the saved password when the user logs in."* (Hashes are one-way—you **re-hash** the typed password and compare hashes!)

### Q2.3 — How does fare calculation work internally without GPS?
- **What the panel is testing:** Algorithmic logic in `RouteData`.
- **Model answer:**
  > "In `RouteData.java`, the 18 route landmarks from `Lipa City` (index 0) to `Tanauan` (index 17) are stored in kilometer order in the `STOPS` array, so each stop's array index equals its kilometer distance from Lipa City. `RouteData.getDistance(origin, destination)` finds both indices and returns `Math.abs(to - from)`. Then `calculateFare()` indexes into `LIPA_TO_TANAUAN.get(km)` and calls `route.getFare(type)`, returning `regularFare` for Regular riders or `discountedFare` for Student, Senior Citizen, and PWD riders—starting at ₱14.00 regular / ₱11.25 discounted for the first 4 km."
- **Source files:** [RouteData.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/service/RouteData.java#L19-L35,L95-L124), [Route.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/model/Route.java#L46-L48), [PassengerType.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/model/PassengerType.java).
- **Follow-up:** *"Does direction (`Lipa → Tanauan` vs. `Tanauan → Lipa`) change the fare between two stops?"* (No, because `Math.abs(to - from)` is symmetric!)
- **Avoid saying:** *"We multiply `regularFare * 0.80` at runtime."* (JeepSync uses the exact quarter-peso rounded LTFRB values stored in `RouteData.FARES[][]`, e.g., `11.25` rather than `11.20`!)

### Q2.4 — Where and why did you use Inheritance, Abstraction, and Polymorphism?
- **What the panel is testing:** 25-point OOP Rubric mastery.
- **Model answer:**
  > "First, in the domain model, abstract `User` defines `getRole()` and `getAllowedModules()`, and `Commuter`, `Driver`, `Owner`, and `Guest` override them polymorphically—so `MainFrame` builds the exact right sidebar with `for (SystemModule m : user.getAllowedModules())` without `if-else` role checks. Second, in the service layer, generic abstract `RecordManager<T extends Storable>` writes loading, CRUD saving, guest temporary mode, and failure rollback once, inherited by `TripManager` and `ExpenseManager`. Third, in the data layer, the `Storage` and `Storable` interfaces let the whole app switch polymorphically between `DatabaseStore` (SQLite) and `TextFileStore` (text files). Fourth, in the UI, all seven screens extend abstract `BasePanel` and override `refresh()`."
- **Source files:** `User.java`, `RecordManager.java`, `Storage.java`, `Storable.java`, `BasePanel.java`, `MainFrame.java`.
- **Follow-up:** *"Show us where polymorphism even appears inside an `enum`."* (`Table.USERS` and `Table.EXPENSES` override `toColumns()` / `toFields()` inside `Table.java`!)
- **Avoid saying:** Giving textbook animal examples (`Dog extends Animal`) instead of naming your own classes!

---

## LEVEL 3 — Advanced Questions (Design Decisions, Failure Handling & Security)

### Q3.1 — Why choose SQLite over MySQL, and what happens if the SQLite driver fails?
- **What the panel is testing:** Architectural trade-off reasoning and fault tolerance.
- **Model answer:**
  > "Because JeepSync is a standalone desktop application, SQLite eliminates external server setup—there's no MySQL daemon, port conflict, or root password needed when running `run.bat` on another computer. The trade-off is that SQLite is local to one machine rather than a shared network server. If `lib/sqlite-jdbc-3.54.1.0.jar` is missing or the database cannot open, `DatabaseStore.open()` throws `DataStorageException`, `JeepSyncSystem.chooseStorage()` catches it, sets `storageNotice`, and returns `TextFileStore`—so `Main.java` notifies the user once and the entire app continues working on pipe-delimited `.txt` files."
- **Source files:** [JeepSyncSystem.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/service/JeepSyncSystem.java#L85-L107), [DatabaseStore.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/data/DatabaseStore.java#L64-L91), [Main.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/Main.java#L39-L44).
- **Follow-up:** *"What happens the first time the SQLite driver IS restored after saving records in `.txt` files?"* (If `database.isEmpty()` is true and `data/users.txt` exists, `database.importFrom(files)` migrates all users, trips, expenses, reports, and tours inside one SQL transaction with `commit()` / `rollback()`!)
- **Avoid saying:** *"If SQLite fails, the program exits with an error."*

### Q3.2 — How does JeepSync prevent SQL injection?
- **What the panel is testing:** Database security understanding.
- **Model answer:**
  > "In `Table.java` and `DatabaseStore.java`, user data is never concatenated into SQL strings. Every `SELECT`, `INSERT`, `UPDATE`, and `DELETE` statement uses `PreparedStatement` with `?` parameter placeholders, and `DatabaseStore.bindValue()` binds values strictly by type using `setString()`, `setLong()`, and `setDouble()`. Because SQLite compiles the SQL structure separately from the bound parameter values, characters like single quotes or `' OR '1'='1` are stored as plain text and can never alter the SQL command."
- **Source files:** [Table.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/data/Table.java#L261-L312), [DatabaseStore.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/data/DatabaseStore.java#L192-L207,L353-L404).
- **Follow-up:** *"Wait—`Table.java` uses `+ tableName` and `+ columns[i]` when building SQL strings! Isn't that string concatenation?"* (Great catch! Those come exclusively from `private final` hardcoded enum constants in `Table.java`, never from user input—and SQL identifiers like table names cannot use `?` placeholders in JDBC.)
- **Avoid saying:** *"We strip single quotes from user input with regex."* (We don't—`PreparedStatement` handles `O'Brien` safely without mangling names!)

### Q3.3 — Evaluate your password hashing in `PasswordUtil.java`. What are its limitations?
- **What the panel is testing:** Honest security literacy (Part M requirement).
- **Model answer:**
  > "`PasswordUtil.hash()` hashes passwords with `MessageDigest.getInstance(\"SHA-256\")` into 64 hex characters, which prevents plain-text passwords from sitting in `jeepsync.db`. However, SHA-256 alone is not modern production password storage for two reasons: first, it has **no per-user random salt**, so two users with the same password get identical hashes and precomputed rainbow tables can attack them; second, SHA-256 is **fast** (1 pass), whereas password hashing should be intentionally slow using key stretching. To upgrade it using only the standard JDK, we would replace single-pass SHA-256 with `PBKDF2WithHmacSHA256` via `SecretKeyFactory`, a 16-byte `SecureRandom` salt per user, and at least 100,000 iterations."
- **Source files:** [PasswordUtil.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/util/PasswordUtil.java#L57-L78).
- **Follow-up:** *"If someone gets physical access to the PC, what else could they access besides password hashes?"* (The entire unencrypted `data/jeepsync.db` file.)
- **Avoid saying:** *"SHA-256 is military-grade encryption so our passwords cannot be cracked."* (Hashing is **not** encryption, and unsalted SHA-256 is fast to brute-force!)

### Q3.4 — How would JeepSync behave if there were 50,000 trip records and multiple users on different PCs?
- **What the panel is testing:** Scalability awareness.
- **Model answer:**
  > "Right now, `JeepSyncSystem.signIn()` loads all of an account's trips and expenses into an `ArrayList` in RAM, and `TripManager.search()` scans them linearly ($O(N)$), while `DatabaseStore` opens a local file connection per write. At 50,000 rows per driver, startup/sign-in loading, linear search, and rebuilding the Swing `DefaultTableModel` on every keystroke would become noticeable, and separate PCs wouldn't share `data/jeepsync.db`. To scale, we would move search, date filtering, and pagination (`LIMIT / OFFSET` with SQL indexes on `(username, recorded_at)`) down into SQLite or a centralized client-server database (PostgreSQL/MySQL) behind a REST API."
- **Source files:** `RecordManager.java:52-68`, `TripManager.java:156-175`, `DatabaseStore.java:118-120`.
- **Follow-up:** *"What about `TextFileStore` at 50,000 rows?"* (Even slower, because `TextFileStore.insert()` reads and rewrites the entire `.txt` file on every single record change!)
- **Avoid saying:** *"It already scales to millions of concurrent users without changes."*

---

## LEVEL 4 — Challenging Panel Curveballs (Code-Specific Stress Tests)

### Q4.1 — *"I see `Lipa City` at 0 km (and ₱40.00 at 17 km) in your Dashboard Fare Matrix, so why can't I select `Lipa City` in your Fare Calculator dropdown?"*
- **What the panel is testing:** Whether you actually read `RouteData.java` vs. guessing!
- **Model answer:**
  > "That comes from `RouteData.getStops()` on line 75 of `RouteData.java`. `STOPS[0]` is `\"Lipa City\"` (the 0 km reference point of the matrix), and `getStops()` loops starting at `int i = 1` (`\"Sabang\"` through `\"Tanauan\"`), matching the stop list of our web counterpart. Because `\"Lipa City\"` is omitted from `getStops()`, the dropdowns offer 17 stops (`Sabang` to `Tanauan`, up to 16 km / ₱38.00), even though `RouteData.calculateFare(\"Lipa City\", \"Tanauan\", ...)` supports index 0 in code. Including index 0 in `getStops()` is a one-line change (`int i = 0`) if terminal-to-terminal 17 km selection is desired."
- **Source files:** [RouteData.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/service/RouteData.java#L19-L35,L70-L80).
- **Follow-up:** *"If I changed `int i = 1` to `int i = 0`, would `FareCalculatorPanel` break if someone picked `Lipa City` for both From and To?"* (No! `Theme.setOptions()` excludes the chosen origin from `To`, and `RouteData.getDistance()` throws `InvalidInputException` if `from == to`!)
- **Avoid saying:** *"Oh, `Lipa City` is in the dropdown, let me scroll for it..."*

### Q4.2 — *"Suppose Driver Juan recorded 30 trips yesterday, didn't click 'Clear All Trips', and logs in today to open Report Viewer. Does Today's Report show 0 trips or 30 trips?"*
- **What the panel is testing:** Deep knowledge of `ReportViewer.buildTodayReport()` vs. `ExpenseManager.getTodayExpenses()`.
- **Model answer:**
  > "It will show **30 trips**. In `ReportViewer.buildTodayReport()` (lines 275–279), `DailyReport` is built from `JeepSyncSystem.getTripManager().getTrips()` and `getExpenseManager().getExpenses()` without filtering by `LocalDate.now()`. JeepSync treats the active `trips` and `expenses` tables as the current shift's working ledger—at end of shift, the driver clicks **Save Today's Report** (which snapshots the figures and full receipt text into `saved_reports`), and then clears the active trips for the next shift. By contrast, `ExpenseManager.getTodayExpenses()` *does* check `expense.isToday()` for the small `'Today ₱...'` note on `ExpenseViewerPanel`. A great enhancement would be filtering `buildTodayReport()` by date or adding a date selector."
- **Source files:** [ReportViewer.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/service/ReportViewer.java#L269-L280), [ExpenseManager.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/service/ExpenseManager.java#L202-L214), [SavedReport.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/model/SavedReport.java#L8-L12).
- **Follow-up:** *"If the driver clicks 'Clear All Trips' after saving today's report, does the Owner lose today's report?"* (The Owner's **Saved Reports** table keeps the submitted `SavedReport` snapshot intact, while the Owner's **live** top cards drop to 0 because live cards read the driver's active `trips` table!)
- **Avoid saying:** *"`DailyReport` automatically filters out yesterday's trips by `recorded_at`."* (False!)

### Q4.3 — *"What happens if our classroom Wi-Fi goes down right before you demonstrate 'Create Account'?"*
- **What the panel is testing:** Awareness of external dependencies (`EmailCode` / Supabase OTP).
- **Model answer:**
  > "Because `EmailCode.PROJECT_URL` and `PUBLISHABLE_KEY` are configured in `EmailCode.java` (lines 36–37), `LoginFrame.register()` requires verifying a 6-digit email OTP through Supabase Auth over HTTPS before calling `UserManager.register()`. Without internet, `HttpURLConnection` catches `IOException`, returns `Answer.OFFLINE`, and displays `'Couldn't reach the email service. Check your internet connection and try again.'` without freezing the UI (because it runs on a daemon worker thread). Meanwhile, signing into all existing accounts in `data/jeepsync.db`, recording trips/expenses, generating boundary reports, and using Guest mode work **100% offline**."
- **Source files:** [EmailCode.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/service/EmailCode.java#L36-L37,L149-L151,L351-L355), [LoginFrame.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/ui/LoginFrame.java#L455-L460), [EmailCodeBox.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/ui/EmailCodeBox.java#L320-L346).
- **Follow-up:** *"How did the developer make it possible to turn off OTP in code or unit tests?"* (`LoginFrame.java:455` checks `if (!JeepSyncSystem.getEmailCode().isSetUp())`—when URL/key are empty, it skips OTP and creates the account immediately; and `JeepSyncSystem.setEmailCode(...)` allows injecting a mock local `EmailCode`!)
- **Avoid saying:** *"JeepSync is 100% offline for every single feature including sign-up."*

### Q4.4 — *"Your `User` class implements `Storable`, and `Guest extends User`. Doesn't that mean `Guest` is `Storable`? What happens if someone passes a `Guest` to `storage.insert()`?"*
- **What the panel is testing:** Deep OOP / Liskov Substitution Principle awareness!
- **Model answer:**
  > "Yes—because `User implements Storable`, `Guest` inherits `Storable`. To prevent a `Guest` from ever being persisted by mistake, `Guest` overrides `isGuest()` to return `true` and overrides `toFields()` (`Guest.java:57-59`) to throw `UnsupportedOperationException(\"Guest accounts are never saved.\")`. Additionally, `JeepSyncSystem.signIn()` gives Guests temporary `TripManager()` and `ExpenseManager()` instances with `storage == null`, and `UserManager.requireAccount()` blocks Guests from profile updates. From a strict OOP design perspective, if we refactored later, only persistent account subclasses—or a separate `PersistentUser` subtype—could implement `Storable` so `Guest` wouldn't need to throw `UnsupportedOperationException`."
- **Source files:** [Guest.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/model/Guest.java#L49-L59), [JeepSyncSystem.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/service/JeepSyncSystem.java#L152-L156), [UserManager.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/service/UserManager.java#L487-L492).
- **Follow-up:** *"What OOP principle relates to a subclass throwing `UnsupportedOperationException` for a parent contract?"* (The **Liskov Substitution Principle [LSP]**—mentioning that as a thoughtful critique will genuinely impress any OOP instructor!)
- **Avoid saying:** *"Guests get saved in `users` and deleted when they log out."* (False—Guests are never written to `users` at all!)

### Q4.5 — *"In `Table.USERS`, `Commuter` has 9 fields, `Owner` has 10, and `Driver` has 11—yet SQLite's `users` table always has 11 columns! How does `DatabaseStore` avoid shifting columns into the wrong place?"*
- **What the panel is testing:** True understanding of `Table.USERS`'s polymorphic `toColumns()` / `toFields()` mapping!
- **Model answer:**
  > "`Table.USERS` overrides `toColumns(String[] fields)` and `toFields(String[] columns)` in `Table.java` (lines 38–76). The SQLite `users` table always has all 11 columns: columns `0..5` are common, column `6` is `owner_username`, column `7` is `boundary_fee`, and columns `8..10` are `last_name`, `first_name`, and `middle_initial`. When saving an `Owner` (whose extra field at `fields[6]` is `boundaryFee`), `Table.USERS.toColumns()` leaves column `6` (`owner_username`) blank `\"\"`, places `fields[6]` into column `7` (`boundary_fee`), and shifts the three name parts into columns `8..10`. When reading back via `SELECT`, `toFields()` reverses that exact mapping based on `columns[0]` (`role`) so `UserManager.createUser()` receives the exact array layout each role expects!"
- **Source files:** [Table.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/data/Table.java#L19-L77,L143-L145), [User.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/model/User.java#L137-L155), [UserManager.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/service/UserManager.java#L76-L109).
- **Follow-up:** *"What value is stored in `users.boundary_fee` (`REAL`) for a `Commuter` in SQLite?"* (`SQL NULL`! Because `columns[7]` is `""` and `DatabaseStore.bindValue()` binds empty `"REAL"` strings using `statement.setNull(index, Types.DOUBLE)` at `DatabaseStore.java:394`!)
- **Avoid saying:** *"We created three separate tables: `commuters`, `drivers`, and `owners`."* (JeepSync uses **Single-Table Inheritance** in `users`!)
