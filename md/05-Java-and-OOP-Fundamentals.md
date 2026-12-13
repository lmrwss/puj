# 05 — Java Fundamentals & Object-Oriented Programming (Part E)

> [!IMPORTANT]
> **Highest-Weighted Rubric Section (25/70 Group Points + Individual Q&A!)**
> On the BatStateU **OOP 101 Final Defense Rubric**, Criterion 1 (*Application of OOP Principles: encapsulation, inheritance, polymorphism, abstraction*) is worth **25 points**—more than functionality (15 pts) or documentation (20 pts)! Every concept below is **100% `CONFIRMED`** in JeepSync's actual Java source code.

---

## PART 1 — The Four Core Pillars of OOP in JeepSync

### 1. Encapsulation
- **Simple definition:** Bundling an object's data (fields) and the rules that protect it inside one class, hiding the fields as `private` so outside code must go through controlled methods (getters/setters/constructors).
- **JeepSync example (`CONFIRMED`):**
  - [PersonName.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/model/PersonName.java#L33-L43): `private final String lastName, firstName, middleInitial;` — the constructor immediately trims extra spaces (`cleanPart`) and strips periods/uppercases the middle initial (`"d." -> "D"` in `cleanInitial`, line `134`). Because there are **no setters**, `PersonName` is completely **immutable**.
  - [User.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/model/User.java#L21-L98): `username`, `name`, `email`, `passwordHash`, and `createdAt` are all `private` (`username` and `createdAt` are also `final`, so an account's username can never be mutated after creation!).
  - [DailyReport.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/model/DailyReport.java#L107-L114): `getTrips()` and `getExpenses()` return `Collections.unmodifiableList(...)`, preventing callers from secretly tampering with a report's internal lists!
- **Why it is useful:** Prevents invalid state (like blank spaces in middle initials, changed usernames, or negative fares) from corrupting records across the UI and database.
- **Possible defense question:** *"Show us encapsulation in JeepSync that goes beyond just generating getters and setters."*
  - **Best answer:** Point to `PersonName` (sanitizes data in constructor + immutable `private final` fields) and `RecordManager.copyOfRecords()` (`RecordManager.java:151`), which wraps a defensive `new ArrayList<>(records)` inside `Collections.unmodifiableList(...)` so UI panels can read trips without mutating the saved list.

---

### 2. Inheritance
- **Simple definition:** Letting child classes (`subclasses`) `extend` a parent class (`superclass`) so they automatically reuse common fields and methods while adding or customizing their own behavior.
- **JeepSync has THREE purposeful inheritance hierarchies (`CONFIRMED`):**
  1. **Domain Model Hierarchy:** `Commuter`, `Driver`, `Owner`, and `Guest` all `extend` abstract [User.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/model/User.java#L19) — sharing `username`, `name`, `email`, `passwordHash`, `createdAt`, `canAccess()`, `getInitials()`, and `toFields()`, while `Driver` adds `ownerUsername` + `otherOwnerFee` and `Owner` adds `boundaryFee`.
  2. **Service / Generic Manager Hierarchy:** [TripManager.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/service/TripManager.java#L23) and [ExpenseManager.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/service/ExpenseManager.java#L25) both `extend` abstract [RecordManager.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/service/RecordManager.java#L25) (`RecordManager<T extends Storable>`) — inheriting `load()`, `addRecord()`, `replaceRecord()`, `removeRecord()`, `removeAllRecords()`, and automatic failure rollback!
  3. **Swing UI Hierarchy:** All 7 module panels (`DashboardPanel`, `FareCalculatorPanel`, `TripViewerPanel`, `ExpenseViewerPanel`, `ReportViewerPanel`, `ProfilePanel`, `AboutPanel`) `extend` abstract [BasePanel.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/ui/BasePanel.java#L25) (which extends `JPanel`), plus `ReadOnlyTableModel extends DefaultTableModel`, `StatusRenderer extends CellRenderer extends DefaultTableCellRenderer`, and custom exceptions extend `Exception` / `RuntimeException`.
- **Why it is useful:** Eliminates duplicated code—for example, persistence rollback logic is written **once** in `RecordManager` instead of being copied into both `TripManager` and `ExpenseManager`.
- **Possible defense question:** *"Why did you make `TripManager` and `ExpenseManager` inherit from `RecordManager` instead of writing two separate classes?"*

---

### 3. Abstraction
- **Simple definition:** Defining *what* an object can do (its contract) while hiding *how* it does it internally, using `abstract` classes and `interface`s that cannot be instantiated directly.
- **JeepSync examples (`CONFIRMED`):**
  - **Interfaces (3):**
    1. [Storage.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/data/Storage.java#L19): Defines `describe()`, `readAll()`, `insert()`, `update()`, `delete()`, `deleteAll()`—hiding whether SQL queries or pipe-delimited `.txt` files are underneath.
    2. [Storable.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/data/Storable.java#L10): Defines `String[] toFields()`—allowing `Storage` to save `User`, `TripRecord`, `Expense`, `SavedReport`, and `FinishedTour` without knowing their classes.
    3. [Refreshable.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/ui/Refreshable.java#L7): Defines `void refresh()`—so `MainFrame` can reload any panel on tab switch.
  - **Abstract Classes (3):**
    1. [User.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/model/User.java#L19,L42-L45): Declares `public abstract String getRole()` and `public abstract List<SystemModule> getAllowedModules()`. You cannot write `new User(...)` because "a user without a role" makes no sense in JeepSync!
    2. [RecordManager.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/service/RecordManager.java#L25,L38-L41): Declares `protected abstract Table table()` and `protected abstract T parse(String[] fields)`.
    3. [BasePanel.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/ui/BasePanel.java#L25,L108): Declares `public abstract void refresh()`.
- **Why it is useful:** Separates high-level business logic from low-level storage and UI details.
- **Possible defense question:** *"Why is `Storage` an `interface` while `User` is an `abstract class`? Why not make both interfaces or both abstract classes?"*
  - **Best answer:** `User` shares **instance state** (`username`, `name`, `email`, `passwordHash`, `createdAt`) and shared concrete behavior (`toFields()`, `getInitials()`) among closely related "is-a" roles, which requires an `abstract class`. `Storage` shares **zero fields** between `DatabaseStore` (which holds a JDBC `url`) and `TextFileStore` (which holds a folder and `'\\'` escape logic)—it is a pure capability contract ("can store records"), so an `interface` is the cleanest fit!

---

### 4. Polymorphism
- **Simple definition:** "Many forms"—calling the **same method** on a parent/interface reference (`User`, `Storage`, `BasePanel`, `Table`), and Java automatically runs the **specific subclass's overridden version** at runtime (dynamic dispatch).
- **JeepSync has FOUR standout polymorphic call sites (`CONFIRMED`):**
  1. **Role Sidebar & Access Polymorphism:** In [MainFrame.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/ui/MainFrame.java#L68,L206), `for (SystemModule module : user.getAllowedModules())` builds 4 menu buttons if `user` is a `Commuter`, 5 if `Owner`, and 7 if `Driver` or `Guest`—with **zero `if (user instanceof ...)`** checks!
  2. **Storage Backend Polymorphism:** In [RecordManager.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/service/RecordManager.java#L80) and [UserManager.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/service/UserManager.java#L60,L187), `storage.insert(...)` and `storage.readAll(...)` execute SQL via JDBC when `storage` is `DatabaseStore`, or rewrite UTF-8 `.txt` lines when `storage` is `TextFileStore`.
  3. **Page Refresh Polymorphism:** In [MainFrame.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/ui/MainFrame.java#L176), `panels.get(module).refresh()` calls `DashboardPanel.refresh()`, `TripViewerPanel.refresh()`, `ReportViewerPanel.refresh()`, etc., through a `BasePanel` reference.
  4. **Enum Constant Polymorphism (Advanced Bonus!):** In [Table.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/data/Table.java#L19-L77,L85-L114), enum constants `Table.USERS` and `Table.EXPENSES` override `toColumns(String[] fields)` and `toFields(String[] columns)` to handle role-variable user fields and legacy 7-field expense lines transparently!
- **Why it is useful:** Adding a 5th user role (e.g., `Dispatcher`) or a 3rd storage engine (e.g., `MySqlStore`) wouldn't require rewriting `MainFrame.buildSidebar()` or `RecordManager`!
- **Possible defense question:** *"Point to one exact line in your code where runtime polymorphism happens and trace what Java executes."*

---

## PART 2 — Essential Java Language Features Used in JeepSync

### 5. Classes and Objects
- **Definition:** A **class** is the blueprint defining fields and methods; an **object** is a concrete instance in memory created with `new`.
- **JeepSync example (`CONFIRMED`):** Class `TripRecord` ([TripRecord.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/model/TripRecord.java#L8)); every time a driver logs a passenger in `TripManager.addTrip()` (`line 92`), `new TripRecord(origin, destination, type, fare, regularFare)` creates a distinct object in heap memory representing that one ride.
- **Defense Q:** *"What is the difference between `TripRecord` and an element inside `TripManager`'s `ArrayList`?"*

### 6. Constructors & `this(...)` / `super(...)` Chaining
- **Definition:** Special methods invoked on `new` to initialize an object's fields; `this(...)` chains to another constructor in the same class, while `super(...)` invokes the parent class constructor.
- **JeepSync examples (`CONFIRMED`):**
  - **`this(...)` constructor chaining:** [Expense.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/model/Expense.java#L27-L50) chains 3 constructors (`2-arg -> 3-arg -> 6-arg master constructor`); also seen in `Driver.java:24-40`, `Owner.java:28-40`, `TripRecord.java:22-42`, `TextFileStore.java:40-47`, and `EmailCode.java:138-146`.
  - **`super(...)` parent chaining:** `Driver` (`line 36`) calls `super(username, name, email, passwordHash, createdAt)` to initialize `User`'s private fields; `DashboardPanel` (`line 29`) calls `super("Dashboard", "")` to set up `BasePanel`.
  - **Private constructors (preventing instantiation of static utility classes):** `JeepSyncSystem` (`line 62`), `RouteData` (`line 41`), `ReportGenerator` (`line 21`), `Format` (`line 25`), `PasswordUtil` (`line 25`), `Theme` (`line 79`).
- **Defense Q:** *"Why is the constructor of `RouteData` or `PasswordUtil` marked `private`?"*

### 7. Method Overloading vs. Method Overriding
- **Definitions:**
  - **Overloading (Compile-time):** Multiple methods/constructors in the **same class** with the **same name** but **different parameter lists**.
  - **Overriding (Runtime):** A **subclass** providing its own implementation of a method declared in its **superclass or interface** with the **exact same signature** (`@Override`).
- **JeepSync Overloading examples (`CONFIRMED`):**
  1. `RouteData.calculateFare(origin, destination, type)` vs. `RouteData.calculateFare(origin, destination)` ([RouteData.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/service/RouteData.java#L116-L131)).
  2. `TripManager.search(String text)` vs. `TripManager.search(String text, PassengerType type)` ([TripManager.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/service/TripManager.java#L151-L156)).
  3. `DailyReport.getPassengers()` (all passengers) vs. `DailyReport.getPassengers(PassengerType type)` ([DailyReport.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/model/DailyReport.java#L121-L128)).
  4. `Theme.card()` vs. `Theme.card(JComponent content)` ([Theme.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/ui/Theme.java#L344-L365)) and `StackPanel.addRow(comp, gap)` vs. `addRow(comp)` ([StackPanel.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/ui/StackPanel.java#L29-L48)).
- **JeepSync Overriding examples (`CONFIRMED`):**
  - `Driver.getRole()`, `Driver.getAllowedModules()`, `Driver.getExtraFields()` (`@Override` on `User`); `Guest.isGuest()`, `Guest.toFields()`; `ReadOnlyTableModel.isCellEditable()` (`@Override` returning `false`); `Avatar.paintComponent(Graphics g)` (`@Override` drawing custom 2D circle).
- **Defense Q:** *"Compare `RouteData.calculateFare` and `User.getRole()`—which one is overloading and which one is overriding?"*

### 8. Access Modifiers (`private`, package-private, `protected`, `public`)
- **Definition:** Keywords controlling which other classes can see a field, constructor, or method.
- **All four levels are purposefully used in JeepSync (`CONFIRMED`):**
  - `private`: Model fields (`User`, `TripRecord`, `Expense`) and internal helpers (`DatabaseStore.connect()`).
  - *Package-private* (no keyword): [JeepSyncSystem.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/service/JeepSyncSystem.java#L286-L302) (`static List<SavedReport> getSavedReportList()`, `saveReport()`, `deleteSavedReport()`) and [UserManager.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/service/UserManager.java#L367) (`void removeAccount(User)`)—accessible *only* to sibling classes in `jeepsync.service`, hidden from `jeepsync.ui`! Also `AppTour` and `MainFrame` share package-private methods inside `jeepsync.ui`.
  - `protected`: `User` constructor and `getExtraFields()` ([User.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/model/User.java#L27,L128)); `RecordManager.addRecord()`, `replaceRecord()`, `removeRecord()`, `records()` ([RecordManager.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/service/RecordManager.java#L74-L153)); `BasePanel.addSection()` ([BasePanel.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/ui/BasePanel.java#L65))—exposed only to subclasses!
  - `public`: Cross-package service APIs and UI entry points.
- **Defense Q:** *"Why did you leave `JeepSyncSystem.getSavedReportList()` without `public` or `private`?"*

### 9. Static vs. Instance Members
- **Definition:** `static` fields/methods belong to the **class itself** (shared once across the whole program); **instance** fields/methods belong to **each individual object**.
- **JeepSync examples (`CONFIRMED`):**
  - **Static ID & Reference Counters:** `TripRecord.lastId` ([TripRecord.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/model/TripRecord.java#L11,L45-L55)) and `Expense.nextReferenceNumber` ([Expense.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/model/Expense.java#L17,L53-L74)) are `private static` with `synchronized` helpers so every new `TripRecord` or `Expense` instance gets a unique ID (`EXP-0001`, `EXP-0002`), while `this.id` and `this.referenceNo` are **instance** fields belonging to that specific record!
  - **Static Constants & Utility Facades:** `Owner.DEFAULT_BOUNDARY_FEE = 1000.00`, `RouteData.STOPS`, `RouteData.FARES`, `Format.peso()`, `PasswordUtil.hash()`, and `JeepSyncSystem`.
- **Defense Q:** *"In `Expense.java`, why is `nextReferenceNumber` `static`, while `referenceNo` is NOT `static`? What bug would happen if `referenceNo` were `static`?"* (Every expense in the table would overwrite and display the exact same reference number!)

### 10. Enums (`enum`)
- **Definition:** A type-safe fixed set of named constants that can also hold fields, constructors, and methods.
- **JeepSync uses 9 enums (`CONFIRMED`):**
  - Top-level domain/data enums: [PassengerType.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/model/PassengerType.java) (`REGULAR`, `STUDENT`, `SENIOR_CITIZEN`, `PWD`), [SystemModule.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/model/SystemModule.java) (7 sidebar pages), [Table.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/data/Table.java) (5 tables + SQL builders).
  - Nested enums: `TripManager.SortOption` (6 sort modes), `ExpenseManager.SortOption` (4 sort modes), `EmailCheck.Status` (7 validation states), `EmailCode.Answer` (12 OTP outcomes), and `AppTour.Mode` / `AppTour.Kind`.
- **Defense Q:** *"Why use an `enum PassengerType` instead of plain `String`s like `"Student"`?"* (Prevents typos at compile time and bundles `isDiscounted()` directly onto each constant!)

### 11. Generics (`<T extends Storable>`)
- **Definition:** Parameterizing a class or method over a type `T` checked at compile time so one implementation works safely for multiple data types without unsafe `Object` casting.
- **JeepSync example (`CONFIRMED`):**
  - `public abstract class RecordManager<T extends Storable>` ([RecordManager.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/service/RecordManager.java#L25)) uses a **bounded type parameter** (`T extends Storable`), guaranteeing that whatever type `T` is (`TripRecord` in `TripManager`, `Expense` in `ExpenseManager`), `storage.insert(table(), accountUsername, record)` can legally pass `record` as a `Storable`!
  - Also `public static <T extends JComponent> T mark(T component, String name)` in [AppTour.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/ui/AppTour.java#L132) returns the exact `JButton`/`JTable`/`JPanel` subtype passed in without casting.
- **Defense Q:** *"What does `<T extends Storable>` mean in `RecordManager`, and why wouldn't `<T>` alone compile on line 80 (`storage.insert(..., record)`)?"*

### 12. Java Collections (`ArrayList`, `HashMap`, `EnumMap`, `HashSet`, `ConcurrentHashMap`) & Arrays
- **All verified in JeepSync (`CONFIRMED`):**
  1. **`ArrayList<E>`:** Ordered, resizable list used across `RecordManager.records`, `UserManager.users`, `JeepSyncSystem.SAVED_REPORTS`, `RouteData`, `DailyReport`, and UI table row mirrors (`shown`).
  2. **`HashMap<K, V>`:** Key-value hash table giving $O(1)$ average lookup:
     - `UserManager.usersByUsername` (`Map<String, User>`, [UserManager.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/service/UserManager.java#L44,L145,L388)) maps lowercase username $\rightarrow$ `User` for instant login lookup.
     - `JeepSyncSystem.FINISHED_TOURS` (`Map<String, FinishedTour>`, [JeepSyncSystem.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/service/JeepSyncSystem.java#L41)) maps lowercase username $\rightarrow$ tour completion record.
     - `DailyReport` ([DailyReport.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/model/DailyReport.java#L30-L32)) uses **three `HashMap`s** (`passengersByType`, `collectionByType`, `discountByType`) keyed by `PassengerType` to aggregate shift totals in one pass.
  3. **`EnumMap<SystemModule, ...>`:** High-efficiency enum-keyed map in [MainFrame.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/ui/MainFrame.java#L45-L47) (`panels`, `menuButtons`, `pageScrolls`).
  4. **`HashSet<String>`:** Tracks existing SQLite column names during schema migration in [DatabaseStore.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/data/DatabaseStore.java#L100).
  5. **`ConcurrentHashMap<String, Long>`:** Thread-safe map tracking per-email OTP send timestamps across background worker threads in [EmailCode.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/service/EmailCode.java#L135).
  6. **1D and 2D Arrays:** `RouteData.STOPS` (`String[]`), `RouteData.FARES` (`double[][]`), `AboutPanel.FEATURES` (`String[][]`), `EmailCheck.editDistance` DP matrix (`int[][]`), `PasswordUtil.RULES` (`String[]`) and `checkRules()` (`boolean[]`).
- **Defense Q:** *"Where did you use `HashMap` vs. `ArrayList` in JeepSync, and why did `UserManager` use both?"* (`ArrayList` preserves registration order for iterating all users/owners/drivers; `HashMap` gives instant $O(1)$ username lookup during login!)

### 13. Exception Handling (`try-catch-finally`, `try-with-resources`, `throw`, `throws`)
- **All verified in JeepSync (`CONFIRMED`):**
  - **Custom Checked Exceptions (`extends Exception`):** `InvalidInputException`, `AuthenticationException`, `DataStorageException`.
  - **Custom Unchecked Exception (`extends RuntimeException`):** `AccessDeniedException`.
  - **`try-with-resources`:** Auto-closes JDBC `Connection`, `Statement`, `PreparedStatement`, and `ResultSet` in [DatabaseStore.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/data/DatabaseStore.java#L80-L81,L147-L154).
  - **Explicit `try-catch-finally`:** Closes file readers/writers in [TextFileStore.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/data/TextFileStore.java#L147-L169,L199-L214) and commits/rolls back/closes the import transaction in [DatabaseStore.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/data/DatabaseStore.java#L286-L333).
  - **Exception Wrapping (Chaining):** `new DataStorageException("Could not ...", cause)` preserves the underlying `SQLException` or `IOException` (`getCause()`).
- **Defense Q:** *"Show us a `finally` block in your code and explain why it is needed there."*

### 14. Event Listeners, Callbacks, Lambdas & Method References
- **Definition:**
  - **Event listeners / callbacks:** Objects passed to UI controls or async workers so code executes *when* an event happens (button click, keystroke, focus loss, double-click, background OTP completion).
  - **Lambda expressions (`e -> ...`) & Method references (`this::save`, `TripRecord::getFare`):** Concise syntax for implementing single-method functional interfaces (`ActionListener`, `Runnable`, `Supplier`, `Consumer`, `Comparator`).
- **JeepSync examples (`CONFIRMED`):**
  - **Anonymous Listener Classes** (for multi-method interfaces): `DocumentListener` and `MouseAdapter` in [Theme.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/ui/Theme.java#L265-L281,L692-L727), `FocusAdapter` in `LoginFrame.java:299`, `WindowAdapter` in `NewEmailDialog.java:54`.
  - **Lambdas (`->`):** `SwingUtilities.invokeLater(() -> { ... })` in `Main.java:24`; `verifyButton.addActionListener(e -> verify())` in `EmailCodeBox.java:105`; `Comparator.comparingInt(trip -> RouteData.getStopOrder(trip.getOrigin()))` in `TripManager.java:187`.
  - **Method References (`::`) & Functional Callbacks (`Runnable`, `Supplier`, `Consumer`):** `MainFrame` passes `this::updateUserBox`, `this::logout`, and `this::startTour` as `Runnable` callbacks into `ProfilePanel` and `AboutPanel` ([MainFrame.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/ui/MainFrame.java#L158-L161))—decoupling child panels from `MainFrame`! And `EmailCodeBox.inBackground(Supplier<EmailCode.Result>, Consumer<EmailCode.Result>)` (`line 320`) uses `java.util.function` callbacks for async OTP handling.
- **Defense Q:** *"How does `ProfilePanel` update the user's initials in `MainFrame`'s sidebar without holding a reference to `MainFrame`?"* (Via the `Runnable onProfileChanged` callback passed as `this::updateUserBox`!)

---

## Knowledge Check
1. Name the **3 abstract classes** and **3 interfaces** in JeepSync.
2. Give **one example of constructor chaining (`this(...)`)** and **one example of method overloading** in JeepSync.
3. How does `Table.USERS` demonstrate polymorphism inside an `enum`?
