# 01 — System Overview (Part A)

## 1. Simple Explanation (Everyday Analogy)
In the Philippines—including along the **Tanauan–Lipa** highway passing right past **BatStateU JPLPC Malvar**—traditional and modern Public Utility Jeepneys (PUJs) run on the **"boundary system."**
- Every day, a **driver** rents a jeepney from an **owner** for a fixed daily amount called the **boundary** (for example, `₱1,000.00`).
- During the shift, passengers (**commuters**—regular riders, students, senior citizens, and PWDs) pay distance-based fares, while the driver pays for diesel, car wash, or minor repairs out of collected cash.
- At the end of the day, the driver subtracts expenses, pays the owner's fixed boundary, and keeps whatever is left as take-home income—or falls **short** ("abono" / unsettled) if collections didn't cover the boundary.

**JeepSync** replaces mental math, paperfare charts, and notebook tallies with one desktop application where commuters check exact regulated fares, drivers log trips and expenses, and drivers and owners transparently compute daily boundary settlements.

---

## 2. Technical Explanation
**JeepSync** (`CONFIRMED` — [Main.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/Main.java#L11-L17)) is a **single-process, role-based, object-oriented Java Swing desktop application** backed by an embedded **SQLite relational database** via **JDBC** (with automatic pipe-delimited UTF-8 file fallback). It implements role-based access control across **four user roles** and **seven functional UI modules**, encapsulating domain rules for LTFRB fare lookup, CRUD transaction management, financial aggregation, and plain-text/CSV report generation.

---

## 3. Problems JeepSync Addresses (`CONFIRMED` — [AboutPanel.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/ui/AboutPanel.java#L51-L63))
1. **Fare Confusion & Overcharging/Undercharging:** Passengers and drivers often guess multi-kilometer fares or miscalculate the 20% LTFRB discount (rounded to ₱0.25 increments) for Students, Senior Citizens, and PWDs along the 18-stop Tanauan–Lipa route.
2. **Manual Shift Bookkeeping for Drivers:** Drivers normally have no structured log of how many regular vs. discounted passengers rode, how much was spent on fuel/repairs, or how close they are to covering their boundary during the shift.
3. **Lack of Boundary Transparency for Owners:** Jeepney owners managing multiple drivers have no consolidated view of per-jeepney collections, expenses, settlement status (`SETTLED` vs. `UNSETTLED`), or archived shift reports.

---

## 4. Target Users & Verified Module Matrix (`CONFIRMED`)

Every module is an enum constant in [SystemModule.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/model/SystemModule.java#L7-L16), and each role subclass overrides `getAllowedModules()`:

| Module (`SystemModule`) | UI Panel Class | Commuter | Driver | Owner | Guest | Verified Capability |
|---|---|:---:|:---:|:---:|:---:|---|
| **Dashboard** | [DashboardPanel.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/ui/DashboardPanel.java) | Yes | Yes | Yes | Yes | Personalized welcome + interactive 18-stop `Lipa → Tanauan` / `Tanauan → Lipa` fare matrix table |
| **Fare Calculator** | [FareCalculatorPanel.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/ui/FareCalculatorPanel.java) | Yes | Yes | Yes | Yes | Computes distance (`km`) and exact Regular or Discounted fare between any two stops |
| **Trip Viewer** | [TripViewerPanel.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/ui/TripViewerPanel.java) | — | Yes | — | Yes* | Add, edit (`TripDialog`), delete, clear all, search, filter by passenger type, and sort passenger trips |
| **Expense Viewer** | [ExpenseViewerPanel.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/ui/ExpenseViewerPanel.java) | — | Yes | — | Yes* | Add/edit (`ExpenseDialog`), delete, search, sort operational expenses + export `.csv` |
| **Report Viewer** | [ReportViewerPanel.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/ui/ReportViewerPanel.java) | — | Yes | Yes | Yes* | Boundary settlement math, owner linking, boundary fee setup, 41-col receipt dialog + `.txt` export, save/view/delete `SavedReport` |
| **Profile** | [ProfilePanel.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/ui/ProfilePanel.java) | Yes | Yes | Yes | Yes* | View account details & storage backend; edit name/email (with OTP), change password, delete account (*read-only notice for Guest*) |
| **About** | [AboutPanel.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/ui/AboutPanel.java) | Yes | Yes | Yes | Yes | Platform overview, LTFRB complaint hotlines (`1342`, Viber, email), replay `AppTour`, and web link |

*\*Guest (`Guest.java`) can test all 7 modules, but `JeepSyncSystem.signIn()` assigns temporary in-memory `TripManager()` and `ExpenseManager()` with `storage == null`, forbids saving `SavedReport`s, hides Edit Profile/Password/Delete forms, and discards everything on Logout (`CONFIRMED` — [JeepSyncSystem.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/service/JeepSyncSystem.java#L152-L156), [ProfilePanel.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/ui/ProfilePanel.java#L84-L90)).*

---

## 5. Overall End-to-End Application Workflow (`CONFIRMED`)

1. **Launch & Storage Setup:** `Main.main()` installs `Theme`, runs `JeepSyncSystem.start()` to open `data/jeepsync.db` (or fall back to `data/*.txt`), loads accounts, saved reports, and tour flags, and displays `LoginFrame` on the **Welcome** view.
2. **Account Access:** The user either **creates an account** (validated locally + 6-digit email OTP via `EmailCode`), **signs in** (`UserManager.login()`), or clicks **Continue as Guest**.
3. **Role-Scoped Workspace + First-Time Tour:** `MainFrame` builds only the sidebar buttons and `CardLayout` panels allowed by `user.getAllowedModules()`, opens `Dashboard`, and triggers the interactive glass-pane `AppTour` if `!JeepSyncSystem.hasFinishedTour(user)`.
4. **Daily Operations (Driver & Owner Loop):**
   - **Owner** signs in $\rightarrow$ opens `Report Viewer` $\rightarrow$ sets their fixed daily boundary fee (e.g., `₱1,200.00`).
   - **Driver** signs in $\rightarrow$ logs passenger trips in `Trip Viewer` and fuel/maintenance costs in `Expense Viewer` $\rightarrow$ opens `Report Viewer` $\rightarrow$ selects their `Owner` from the dropdown $\rightarrow$ views live `Net Collection`, `Driver Income`, and `SETTLED`/`UNSETTLED` status $\rightarrow$ clicks **Save Today's Report** (creating a permanent `SavedReport` snapshot in `saved_reports` with reference `JS-YYYYMMDD-XXXX`) and optionally clears active trips for the next shift.
   - **Owner** signs in $\rightarrow$ opens `Report Viewer` $\rightarrow$ sees live per-jeepney and combined fleet totals across all linked drivers, plus every driver's submitted `SavedReport` receipts.

---

## 6. Alignment with BatStateU OOP 101 Project Requirements (`CONFIRMED`)

| BatStateU OOP 101 Requirement (PDF 1) | Verified JeepSync Implementation |
|---|---|
| **A.1** Clear purpose & target users | Tanauan–Lipa PUJ platform for Commuters, Drivers, Owners, plus Guest mode |
| **A.2** Main menu / navigation system | `MainFrame` left sidebar + `CardLayout` driven by `SystemModule` enum |
| **A.3** Add, view, update, delete (CRUD) | Full CRUD on Accounts (`ProfilePanel`), Trips (`TripViewerPanel`), Expenses (`ExpenseViewerPanel`), and Create/View/Update-same-day/Delete on `SavedReport` |
| **A.4** Searching and sorting | Linear substring + type filter search and multi-option `Comparator` sorting in `TripManager` (6 sort modes) and `ExpenseManager` (4 sort modes) |
| **A.5** Calculations / transactions | Distance & fare lookup (`RouteData`), trip discount calculation (`TripRecord`), daily/total expenses (`ExpenseManager`), boundary settlement (`DailyReport`) |
| **A.6–A.7** Input validation & clear prompts | `InvalidInputException` with plain-English messages, live `PasswordRulesBox`, live `EmailCheck` typo suggestions, confirmation dialogs before destructive actions |
| **F (Optional Bonus!)** SQLite + JDBC Database | Implemented in `DatabaseStore` + `Table` using JDBC `PreparedStatement` for all 5 tables! |

---

## 7. Defense Relevance & Knowledge Check

### Why the Panel Asks About This
Your demonstration begins with explaining *what JeepSync is* and *why it is not just a simple calculator*. Emphasizing the **connected workflow between Commuter, Driver, and Owner** immediately shows system-level thinking.

### Knowledge Check (Test Yourself!)
1. Which modules can an **Owner** open, and why does an Owner **not** have `Trip Viewer` or `Expense Viewer` in their sidebar?
2. How does JeepSync know which drivers belong to which Owner (how many "jeepneys" an Owner has)?
3. If a **Guest** records 5 trips and 2 expenses and changes the boundary fee to `₱800.00`, where are those records stored, and what happens when they click **Logout**?
