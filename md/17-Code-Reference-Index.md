# 17 — Complete 59-File Code Reference Index

Use this index during study—or right before walking into your defense—to locate **every single `.java` file** in [PUJ - Copy/src/jeepsync/](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync) and know its exact responsibility and key methods at a glance.

---

## 1. Quick Lookup: "If the Panel Asks About X, Open File Y"

| Topic Asked by Panelist | Primary File to Open | Key Method / Lines |
|---|---|---|
| Startup, EDT & Fallback Dialogs | [Main.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/Main.java) | `main()` (`21–48`) |
| Storage Selection & Session Lifecycle | [JeepSyncSystem.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/service/JeepSyncSystem.java) | `start()` (`70`), `chooseStorage()` (`85`), `signIn()` (`147`), `deleteAccount()` (`202`) |
| JDBC Connection, `PreparedStatement` & Transactions | [DatabaseStore.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/data/DatabaseStore.java) | `open()` (`64`), `addMissingColumns()` (`98`), `readAll`/`insert`/`update`/`delete` (`140–269`), `importFrom()` (`281`) |
| SQL Queries & 5 Database Tables | [Table.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/data/Table.java) | `USERS..FINISHED_TOURS` (`19–128`), `createTableSql()..whereKey()` (`226–312`) |
| Text-File Fallback & Pipe Escaping | [TextFileStore.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/data/TextFileStore.java) | `readRecords()` (`136`), `writeTextFile()` (`188`), `splitFields()` / `escape()` (`237–287`) |
| Abstract User & Role Polymorphism | [User.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/model/User.java) | `getRole()` (`42`), `getAllowedModules()` (`45`), `canAccess()` (`48`), `toFields()` (`137`) |
| Registration, Login & `ArrayList`+`HashMap` | [UserManager.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/service/UserManager.java) | `register()` (`163`), `checkNewAccount()` (`197`), `login()` (`243`), `getDriversOf()` (`436`) |
| Email Typo Distance & Gmail Rules | [EmailCheck.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/service/EmailCheck.java) | `of()` (`63`), `suggestDomain()` (`105`), `gmailProblem()` (`137`), `editDistance()` (`159`) |
| Supabase HTTPS 6-Digit Email OTP | [EmailCode.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/service/EmailCode.java) & [EmailCodeBox.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/ui/EmailCodeBox.java) | `send()` (`172`), `check()` (`218`), `post()` (`309`); `inBackground()` (`EmailCodeBox:320`) |
| Password Rules & SHA-256 Hashing | [PasswordUtil.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/util/PasswordUtil.java) | `checkRules()` (`30`), `validate()` (`44`), `hash()` (`57`) |
| 18-Stop Matrix & Distance/Fare Math | [RouteData.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/service/RouteData.java) | `STOPS` & `FARES` (`19–35`), `getDistance()` (`95`), `calculateFare()` (`116, 127`) |
| Generic CRUD & Failure Rollback | [RecordManager.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/service/RecordManager.java) | `load()` (`52`), `addRecord()` (`74`), `replaceRecord()` (`91`), `removeRecord()` (`108`) |
| Trip CRUD, Search & Matrix Sorting | [TripManager.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/service/TripManager.java) | `addTrip()` (`86`), `search()` (`151, 156`), `sort()` (`178`) |
| Expense CRUD, Validation & CSV Export | [ExpenseManager.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/service/ExpenseManager.java) | `addExpense()` (`86`), `exportToCsv()` (`226`), `parseAmount()` (`254`) |
| Boundary Settlement Math & `HashMap`s | [DailyReport.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/model/DailyReport.java) | `computeTotals()` (`58`), `getNetCollection()` (`164`), `getDriverIncome()` (`169`), `isSettled()` (`174`) |
| Owner-Driver Linking & Saved Reports | [ReportViewer.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/service/ReportViewer.java) | `getBoundaryFee()` (`81`), `buildOwnerReport()` (`296`), `saveTodayReport()` (`348`) |
| Sidebar, `EnumMap` & `CardLayout` | [MainFrame.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/ui/MainFrame.java) | `MainFrame()` (`57`), `showModule()` (`169`), `buildSidebar()` (`188`) |
| Glass-Pane Onboarding Spotlight Tour | [AppTour.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/ui/AppTour.java) | `mark()` (`132`), `buildSteps()` (`310`), `offer()` (`812`), `goTo()` (`1017`) |

---

## 2. Full Inventory of All 59 Java Files (`CONFIRMED`)

### Package 1: `jeepsync` (1 file)
1. [Main.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/Main.java) (49 lines) — Application entry point (`main`), EDT bootstrap, startup error/notice dialogs, opens `LoginFrame`.

### Package 2: `jeepsync.data` (5 files)
2. [Storage.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/data/Storage.java) (39 lines) — *Interface*: persistence abstraction (`describe`, `readAll`, `insert`, `update`, `delete`, `deleteAll`).
3. [Storable.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/data/Storable.java) (15 lines) — *Interface*: serialization contract (`String[] toFields()`).
4. [Table.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/data/Table.java) (313 lines) — *Enum*: metadata & parameterized SQL builder for `USERS`, `TRIPS`, `EXPENSES`, `SAVED_REPORTS`, `FINISHED_TOURS` (with constant-specific overrides on `USERS` and `EXPENSES`).
5. [DatabaseStore.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/data/DatabaseStore.java) (464 lines) — *Class (`implements Storage`)*: SQLite JDBC engine, `PRAGMA table_info` schema evolution, typed `PreparedStatement` binding, transactional `importFrom()`.
6. [TextFileStore.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/data/TextFileStore.java) (301 lines) — *Class (`implements Storage`)*: UTF-8 pipe-delimited (`|`) file fallback with `\` escaping, plus static `writeTextFile()`.

### Package 3: `jeepsync.exception` (4 files)
7. [AccessDeniedException.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/exception/AccessDeniedException.java) (18 lines) — *Unchecked (`extends RuntimeException`)*: role/authorization violation guard.
8. [AuthenticationException.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/exception/AuthenticationException.java) (15 lines) — *Checked (`extends Exception`)*: invalid login username or password.
9. [DataStorageException.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/exception/DataStorageException.java) (17 lines) — *Checked (`extends Exception`)*: wraps `SQLException`, `IOException`, or `ClassNotFoundException`.
10. [InvalidInputException.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/exception/InvalidInputException.java) (17 lines) — *Checked (`extends Exception`)*: user-facing form/domain validation error.

### Package 4: `jeepsync.model` (15 files)
11. [User.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/model/User.java) (162 lines) — *Abstract class (`implements Storable`)*: base account fields, `getInitials()`, `canAccess()`, template `toFields()`.
12. [Commuter.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/model/Commuter.java) (35 lines) — *Subclass (`extends User`)*: passenger role (4 modules).
13. [Driver.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/model/Driver.java) (89 lines) — *Subclass (`extends User`)*: driver role (7 modules), `ownerUsername`, `otherOwnerFee`, `OTHER_OWNER = "other"`.
14. [Owner.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/model/Owner.java) (69 lines) — *Subclass (`extends User`)*: owner role (5 modules), `boundaryFee`, `DEFAULT_BOUNDARY_FEE = 1000.00`.
15. [Guest.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/model/Guest.java) (60 lines) — *Subclass (`extends User`)*: temporary session role (7 modules, `isGuest() -> true`, `toFields() -> UnsupportedOperationException`).
16. [PersonName.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/model/PersonName.java) (146 lines) — *Final immutable value class*: cleans `lastName`, `firstName`, `middleInitial`, builds `getFullName()`, splits legacy names (`fromFullName()`).
17. [SystemModule.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/model/SystemModule.java) (33 lines) — *Enum*: the 7 application modules in sidebar order.
18. [PassengerType.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/model/PassengerType.java) (65 lines) — *Enum*: `REGULAR`, `STUDENT`, `SENIOR_CITIZEN`, `PWD` with `isDiscounted()` and `fromLabel()`.
19. [Route.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/model/Route.java) (54 lines) — *Class*: one row of the `Tanauan - Lipa` fare matrix (`destination`, `kilometer`, `regularFare`, `discountedFare`).
20. [TripRecord.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/model/TripRecord.java) (106 lines) — *Class (`implements Storable`)*: single passenger trip with monotonic `nextId()`, `fare`, `regularFare`, `getDiscount()`.
21. [Expense.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/model/Expense.java) (125 lines) — *Class (`implements Storable`)*: operational expense with 3 chained constructors, `EXP-0001` counter, `PAYMENT_METHODS`, `isToday()`.
22. [Jeepney.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/model/Jeepney.java) (32 lines) — *Class*: pairs one `Driver` with their chosen `Owner` on `Route.ROUTE_NAME`.
23. [DailyReport.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/model/DailyReport.java) (211 lines) — *Class*: computes passenger/collection/discount `HashMap` breakdowns, `getNetCollection()`, `getDriverIncome()`, `getAmountShort()`, `isSettled()`, and combined fleet summary.
24. [SavedReport.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/model/SavedReport.java) (138 lines) — *Class (`implements Storable`)*: persisted daily report snapshot with `JS-YYYYMMDD-XXXX` reference and full `reportText`.
25. [FinishedTour.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/model/FinishedTour.java) (39 lines) — *Class (`implements Storable`)*: tracks `(username, finishedOn)` for accounts that completed/skipped `AppTour`.

### Package 5: `jeepsync.service` (10 files)
26. [JeepSyncSystem.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/service/JeepSyncSystem.java) (380 lines) — *Final static facade*: storage startup/fallback, `signIn`/`signOut`, cascade `deleteAccount`, cross-account trip/expense loader for Owners, `SAVED_REPORTS` & `FINISHED_TOURS`.
27. [UserManager.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/service/UserManager.java) (498 lines) — *Class*: `ArrayList` + `HashMap` user store, `register`, `checkNewAccount`, `login`, `updateProfile`, `changePassword`, `getOwners`, `getDriversOf`.
28. [EmailCheck.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/service/EmailCheck.java) (187 lines) — *Final class*: email shape, uniqueness, Gmail rules, and Damerau-Levenshtein domain typo suggestion.
29. [EmailCode.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/service/EmailCode.java) (441 lines) — *Class*: `HttpURLConnection` client for Supabase Auth `/auth/v1/otp` and `/auth/v1/verify` with 60s `ConcurrentHashMap` cooldown.
30. [RouteData.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/service/RouteData.java) (145 lines) — *Final static class*: 18-stop `STOPS` array, `FARES[][]` lookup matrix, `getDistance()`, overloaded `calculateFare()`.
31. [RecordManager.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/service/RecordManager.java) (159 lines) — *Abstract generic class (`<T extends Storable>`)*: shared `load`, `addRecord`, `replaceRecord`, `removeRecord`, `removeAllRecords` with failure rollback.
32. [TripManager.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/service/TripManager.java) (261 lines) — *Subclass (`extends RecordManager<TripRecord>`)*: trip CRUD, overloaded `search`, 6-mode `SortOption` `Comparator` sort, totals.
33. [ExpenseManager.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/service/ExpenseManager.java) (305 lines) — *Subclass (`extends RecordManager<Expense>`)*: expense CRUD, `parseAmount`, `search`, 4-mode `SortOption` sort, daily/total sums, `exportToCsv`.
34. [ReportViewer.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/service/ReportViewer.java) (462 lines) — *Class*: role-guarded report controller—boundary fee rules, owner selection, single & combined `DailyReport` builders, `SavedReport` submission/filtering/deletion.
35. [ReportGenerator.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/service/ReportGenerator.java) (147 lines) — *Final static class*: 41-char monospaced plain-text receipt formatter and `.txt` file exporter.

### Package 6: `jeepsync.ui` (22 files)
36. [Theme.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/ui/Theme.java) (864 lines) — *Final static UI factory*: brand colors, fonts, `install()`, styled buttons/cards/inputs/combos/tables, listeners, custom table cell renderers.
37. [Refreshable.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/ui/Refreshable.java) (10 lines) — *Interface*: `void refresh()` contract for navigable pages.
38. [BasePanel.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/ui/BasePanel.java) (142 lines) — *Abstract class (`extends JPanel implements Refreshable, Scrollable`)*: shared page title, subtitle, error banner, guest notice, `requireChoice()`, viewport-width tracking.
39. [StackPanel.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/ui/StackPanel.java) (71 lines) — *Class (`extends JPanel`)*: vertical `GridBagLayout` stack with `FitToWidth` wrapper preventing horizontal overflow collapse.
40. [ReadOnlyTableModel.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/ui/ReadOnlyTableModel.java) (20 lines) — *Subclass (`extends DefaultTableModel`)*: overrides `isCellEditable` to `false`.
41. [Avatar.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/ui/Avatar.java) (64 lines) — *Custom `JComponent`*: draws antialiased red circle with white user initials.
42. [PasswordRulesBox.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/ui/PasswordRulesBox.java) (69 lines) — *Reusable `JPanel`*: live green-check / red-cross checklist following a `JPasswordField`.
43. [EmailCodeBox.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/ui/EmailCodeBox.java) (419 lines) — *Reusable `StackPanel`*: `"Check your email"` OTP UI with `DigitsOnly` `DocumentFilter`, 60s countdown `Timer`, and daemon worker thread.
44. [LoginFrame.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/ui/LoginFrame.java) (707 lines) — *`JFrame`*: Welcome, Sign In, Create Account (with 600ms live email check), and Email OTP views.
45. [MainFrame.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/ui/MainFrame.java) (305 lines) — *`JFrame`*: role-filtered blue sidebar + `EnumMap` + `CardLayout` page switcher + `AppTour` glass pane.
46. [DashboardPanel.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/ui/DashboardPanel.java) (77 lines) — *`BasePanel`*: personalized greeting + reversible 18-stop Route Fare Matrix table.
47. [FareCalculatorPanel.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/ui/FareCalculatorPanel.java) (92 lines) — *`BasePanel`*: interactive From/To/Passenger Type fare calculator.
48. [TripViewerPanel.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/ui/TripViewerPanel.java) (426 lines) — *`BasePanel`*: trip summary cards, Record Passenger Trip form with live preview, search/filter/sort table, Edit/Delete/Clear All.
49. [TripDialog.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/ui/TripDialog.java) (148 lines) — *Modal `JDialog`*: edit an existing `TripRecord`.
50. [ExpenseViewerPanel.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/ui/ExpenseViewerPanel.java) (303 lines) — *`BasePanel`*: expense summary cards (total + today), search/sort table, Add/Edit/Delete, Export CSV.
51. [ExpenseDialog.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/ui/ExpenseDialog.java) (139 lines) — *Modal `JDialog`*: add new or edit existing `Expense`.
52. [ReportViewerPanel.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/ui/ReportViewerPanel.java) (875 lines) — *`BasePanel`*: 6 settlement summary cards, Owner per-jeepney table, Boundary Settlement & Owner/Fee controls, Passenger-Type table, Today's Receipt & Saved Reports.
53. [ReportDialog.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/ui/ReportDialog.java) (126 lines) — *Modal `JDialog`*: monospaced receipt viewer with `.txt` export and contextual Save/Delete buttons.
54. [ProfilePanel.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/ui/ProfilePanel.java) (416 lines) — *`BasePanel`*: user badge, Account Information & module chips, Edit Profile, Change Password, Delete Account (or Guest notice).
55. [NewEmailDialog.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/ui/NewEmailDialog.java) (109 lines) — *Modal `JDialog`*: wraps `EmailCodeBox` to verify a changed profile email.
56. [AboutPanel.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/ui/AboutPanel.java) (394 lines) — *`BasePanel`*: platform intro, LTFRB hotlines, objectives, core features, `AppTour` replay card, website link.
57. [AppTour.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/ui/AppTour.java) (2,378 lines) — *Glass-pane `JComponent`*: animated spotlight, moving pointer, auto-page-switching step engine (12/24/18/22 steps), keyboard navigation, and completion confetti.

### Package 7: `jeepsync.util` (2 files)
58. [Format.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/util/Format.java) (54 lines) — *Final static helper*: `peso()`, `amount()`, `longDate()`, `plural()`, font-aware `₱` / `"PHP "` currency symbol.
59. [PasswordUtil.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/util/PasswordUtil.java) (79 lines) — *Final static helper*: 5 password complexity `RULES`, `checkRules()`, `validate()`, and `hash()` (SHA-256).
