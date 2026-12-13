# 00 — START HERE: JeepSync OOP 101 Master Defense Hub

Welcome to your complete academic defense preparation package for **JeepSync** (*Public Utility Jeepney Fare Calculation and Boundary-Based Management Platform*), built in **Java Swing** for **Batangas State University — JPLPC Malvar Campus (CICS, OOP 101 Final Project, AY 2026–2027)**.

Every fact in these guides is verified directly against the **59 Java source files** in [PUJ - Copy/src/jeepsync/](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync) and labeled using strict evidence tags:
- **`CONFIRMED`** — directly proven in the desktop Java source code (with file, method, and line citations).
- **`PARTIALLY CONFIRMED`** — partially implemented or conditionally active.
- **`NOT FOUND`** — absent from the desktop Java codebase.
- **`RECOMMENDATION`** — honest improvement you can propose to the panel if asked *"How would you improve this?"*

---

## 1. How Your Panel Will Score You (BatStateU OOP 101 Final Defense Rubric)

Your official **OOP 101 Final Defense Rubric** totals **100 points** (**70 Group + 30 Individual**):

| Rubric Criterion | Max Points | What "Excellent" Requires | Primary Study Guides |
|---|---|---|---|
| **1. Application of OOP Principles** *(Group)* | **25 pts** | All four pillars (**Encapsulation, Inheritance, Polymorphism, Abstraction**) correctly and purposefully applied (23–25) | `05-Java-and-OOP-Fundamentals.md`, `07-User-Roles-and-Permissions.md`, `06-Database-and-Storage.md` |
| **2. Program Functionality** *(Group)* | **15 pts** | Runs without errors; all required features work; handles invalid input cleanly (14–15) | `04`, `08`, `09`, `10`, `11`, `13` |
| **3. Class Design & Code Quality** *(Group)* | **10 pts** | Well-structured classes across packages, clear naming, consistent style, reusability without duplication (9–10) | `03-System-Architecture.md`, `14-Architecture-Review.md`, `17-Code-Reference-Index.md` |
| **4. Documentation** *(Group)* | **20 pts** | Complete, accurate, and consistent with the actual code (17–20) | `01-System-Overview.md`, `diagrams/*`, Doc-vs-Code notes in `14` |
| **5. Oral Defense / Q&A** *(Individual)* | **20 pts** | Explains every part of the code confidently and answers all panel questions accurately (17–20) | `15-Defense-Question-Bank.md`, `16-Mock-Defense.md` |
| **6. Presentation & Demo** *(Individual)* | **10 pts** | Clear, organized, well-paced live demonstration within the time limit (9–10) | `18-Final-Presentation-Guide.md` |

> [!TIP]
> **Notice where 45 of the 100 points live!**
> **OOP Principles (25 pts) + Individual Oral Q&A (20 pts) = 45 points.** When a panelist asks *"Where did you use polymorphism?"*, never recite a textbook definition alone—immediately name the exact JeepSync interface or abstract class (`Storage`, `User`, `RecordManager<T>`, `BasePanel`), the exact method (`getAllowedModules()`, `readAll()`, `refresh()`), and *why* it prevented duplicate `if-else` chains.

---

## 2. If You Only Remember 5 Things About JeepSync

1. **Purpose & Real-World Route (`CONFIRMED`):** JeepSync automates LTFRB distance-based fare calculation along the **17 km Tanauan–Lipa route** (18 stops in [RouteData.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/service/RouteData.java#L19-L35)) and digitizes the Filipino jeepney **boundary system** (`Driver Income = Total Collection - Operational Expenses - Fixed Boundary Fee` in [DailyReport.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/model/DailyReport.java#L163-L171)).
2. **Clean 3-Layer Architecture (`CONFIRMED`):** `jeepsync.ui` (22 Swing classes) $\rightarrow$ `jeepsync.service` (10 business managers) $\rightarrow$ `jeepsync.data` (5 persistence classes), sharing `jeepsync.model` (15 domain classes/enums), `jeepsync.exception` (4 custom exceptions), and `jeepsync.util` (2 static helpers). **Zero SQL exists inside UI classes.**
3. **Dual Persistence Engine via `Storage` Interface (`CONFIRMED`):** Normally saves to a local **SQLite database** (`data/jeepsync.db`) via JDBC `PreparedStatement` ([DatabaseStore.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/data/DatabaseStore.java)); if `sqlite-jdbc-3.54.1.0.jar` is missing, [JeepSyncSystem.chooseStorage()](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/service/JeepSyncSystem.java#L85-L107) automatically falls back to pipe-delimited UTF-8 text files ([TextFileStore.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/data/TextFileStore.java)).
4. **Four Polymorphic Roles (`CONFIRMED`):** Abstract [User.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/model/User.java) has four subclasses—`Commuter` (4 modules), `Driver` (all 7 modules), `Owner` (5 modules), and `Guest` (all 7 modules in RAM only, discarded on logout).
5. **Know Your Honest Limitations (`CONFIRMED`):**
   - Passwords use single-pass **unsalted SHA-256** ([PasswordUtil.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/util/PasswordUtil.java#L57-L78))—better than plain text, but not modern salted PBKDF2/bcrypt.
   - Sign-up and email edits require internet while Supabase OTP constants are filled in ([EmailCode.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/service/EmailCode.java#L36-L37)).
   - `"Lipa City"` (`index 0`, `0 km`) is the matrix origin in `RouteData.STOPS`, while dropdowns (`RouteData.getStops()`) start at `"Sabang"` (`index 1`) through `"Tanauan"` (`index 17`), capping selectable trips at **16 km (₱38.00 / ₱30.50)**.
   - `DailyReport` totals all currently stored trips and expenses in the driver's working ledger until cleared (`Clear All Trips` / deleting expenses).

---

## 3. Recommended Study Order (3-Pass Mastery Plan)

### Pass 1 — Big Picture & Demo Readiness (60–90 mins)
1. [01-System-Overview.md](./01-System-Overview.md) & [02-Technology-Stack.md](./02-Technology-Stack.md)
2. [03-System-Architecture.md](./03-System-Architecture.md) + C4 diagrams in `diagrams/`
3. [04-Startup-and-Authentication.md](./04-Startup-and-Authentication.md)
4. [18-Final-Presentation-Guide.md](./18-Final-Presentation-Guide.md)

### Pass 2 — OOP Pillars, Persistence & Feature Deep Dives (2–3 hours)
5. [05-Java-and-OOP-Fundamentals.md](./05-Java-and-OOP-Fundamentals.md) *(Worth 25 Group pts!)*
6. [06-Database-and-Storage.md](./06-Database-and-Storage.md)
7. [07-User-Roles-and-Permissions.md](./07-User-Roles-and-Permissions.md)
8. [08-Fare-Calculation.md](./08-Fare-Calculation.md)
9. [09-Trip-Management.md](./09-Trip-Management.md) & [10-Expense-Management.md](./10-Expense-Management.md)
10. [11-Reports-and-Boundary-Management.md](./11-Reports-and-Boundary-Management.md)
11. [12-User-Interface-and-Navigation.md](./12-User-Interface-and-Navigation.md)

### Pass 3 — Tough Panel Questions, Weaknesses & Mock Defense (1.5–2 hours)
12. [13-Security-and-Exception-Handling.md](./13-Security-and-Exception-Handling.md)
13. [14-Architecture-Review.md](./14-Architecture-Review.md) *(Honest trade-offs & doc-vs-code discrepancies)*
14. [15-Defense-Question-Bank.md](./15-Defense-Question-Bank.md) & [17-Code-Reference-Index.md](./17-Code-Reference-Index.md)
15. [16-Mock-Defense.md](./16-Mock-Defense.md) *(Interactive 1-on-1 practice with me when you're ready!)*

---

## 4. "The Spine" — Top 12 Source Files to Open Before Your Defense

If you only have **one hour** to read actual `.java` files in VS Code before walking into the defense room, read these 12 in this exact order:

1. [Main.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/Main.java) (49 lines) — EDT startup, `Theme.install()`, `JeepSyncSystem.start()`, `LoginFrame`.
2. [JeepSyncSystem.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/service/JeepSyncSystem.java) (380 lines) — Storage selection/fallback, user session (`signIn`/`signOut`), account deletion cascade, tour & report state.
3. [User.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/model/User.java) + [Driver.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/model/Driver.java) + [Owner.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/model/Owner.java) — Abstract parent + polymorphic roles and `getAllowedModules()`.
4. [Storage.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/data/Storage.java) + [Table.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/data/Table.java) — Persistence abstraction + enum-generated parameterized SQL for all 5 tables.
5. [DatabaseStore.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/data/DatabaseStore.java) — JDBC connection, `PreparedStatement` binding, `PRAGMA table_info` auto-migration, and transactional `importFrom`.
6. [RecordManager.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/service/RecordManager.java) — Generic `RecordManager<T extends Storable>` with automatic in-memory rollback on disk failure.
7. [RouteData.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/service/RouteData.java) — 18-stop Tanauan–Lipa fare matrix and `Math.abs(to - from)` distance lookup.
8. [TripManager.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/service/TripManager.java) & [ExpenseManager.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/service/ExpenseManager.java) — CRUD, linear search, `Comparator` sorting, CSV export.
9. [DailyReport.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/model/DailyReport.java) & [ReportViewer.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/service/ReportViewer.java) — `HashMap` fare breakdown, boundary settlement math, driver-owner linking, and saved reports.
10. [UserManager.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/service/UserManager.java) & [PasswordUtil.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/util/PasswordUtil.java) — Registration validation, `ArrayList` + `HashMap` dual indexing, SHA-256 hashing.
11. [LoginFrame.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/ui/LoginFrame.java) & [EmailCode.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/service/EmailCode.java) — Welcome/Sign-In/Register screens, live email typo check, and background Supabase OTP verification.
12. [MainFrame.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/ui/MainFrame.java) & [BasePanel.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/ui/BasePanel.java) — Role-driven sidebar, `EnumMap`, `CardLayout`, and polymorphic `refresh()`.
