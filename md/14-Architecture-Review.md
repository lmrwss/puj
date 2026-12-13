# 14 — Architecture Review & Honest System Limitations (Part N)

*(Produced following the `architecture-review` and `investigate-codebase` evidence methodology across Data, Application, Security, UX, and Documentation lenses.)*

---

## 1. Executive Assessment (For a 2nd-Year BSIT OOP 101 Final Project)
JeepSync is **well above typical introductory OOP 101 scope**:
- Its **package modularity** (`ui` $\rightarrow$ `service` $\rightarrow$ `data` with decoupled `model`, `exception`, and `util`), **meaningful OOP abstractions** (`User`, `RecordManager<T extends Storable>`, `Storage`, `Storable`, `BasePanel`, `Refreshable`), **resilient dual storage** (SQLite JDBC + automatic `.txt` fallback + transactional migration + forward `ALTER TABLE` evolution), and **polished Swing UX** (`StackPanel.FitToWidth`, background OTP worker thread, animated glass-pane `AppTour`) demonstrate strong software engineering discipline.
- At the same time, every real system has **architectural trade-offs and limitations**. Understanding them honestly lets you answer even the toughest panel critique calmly and accurately.

---

## 2. Verified Architectural Strengths (`CONFIRMED`)

1. **True Separation of Concerns:** Zero `java.sql.*` or file I/O calls exist inside any Swing UI class; zero UI or service imports exist inside `jeepsync.data` or `jeepsync.model`.
2. **DRY (Don't Repeat Yourself) Through Generics & Metadata:**
   - `RecordManager<T extends Storable>` ([RecordManager.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/service/RecordManager.java)) centralizes load, CRUD persistence, guest temporary storage, and failure rollback in 159 lines.
   - `Table` ([Table.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/data/Table.java)) generates `CREATE TABLE`, `ALTER TABLE`, `SELECT`, `INSERT`, `UPDATE`, and `DELETE` SQL from one column-metadata array per table—eliminating copy-pasted SQL typos.
3. **Graceful Degradation & Self-Healing Data:**
   - Automatic fallback to `TextFileStore` when `sqlite-jdbc-*.jar` is absent ([JeepSyncSystem.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/service/JeepSyncSystem.java#L85-L107)).
   - Automatic `PRAGMA table_info` + `ALTER TABLE ADD COLUMN` schema evolution ([DatabaseStore.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/data/DatabaseStore.java#L98-L116)).
   - Row-level fault tolerance that skips single corrupted rows instead of crashing startup.
4. **Non-Blocking UI Concurrency:** Network OTP requests execute on a background daemon thread (`EmailCodeBox.inBackground()`, [EmailCodeBox.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/ui/EmailCodeBox.java#L320-L346)) with EDT marshaling (`SwingUtilities.invokeLater`) and stale-response cancellation (`myRun == run`).

---

## 3. Verified Weaknesses, Edge Cases & Doc-vs-Code Discrepancies

Every item below clearly distinguishes whether it is an **Actual Defect / Discrepancy** today or an **Architectural Limitation / Future Recommendation**:

---

### Finding 1 — Documentation vs. Code Discrepancies in `JAVA-README.md`
- **Classification:** **Current Documentation Defect (`CONFIRMED`)**
- **Issue:** Two statements in `JAVA-README.md` are out of sync with the current Swing implementation:
  1. `JAVA-README.md:43` claims App Tour step counts are *"Commuter 7, Driver 12, Owner 10, Guest 12"*, whereas `AppTour.buildSteps()` ([AppTour.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/ui/AppTour.java#L494-L512)) actually builds **Commuter = 12, Driver = 24, Owner = 18, Guest = 22** steps!
  2. `JAVA-README.md:50` says *"Profile → App Tour → Start the tour again"*, whereas the replay card was moved to **About $\rightarrow$ App Tour $\rightarrow$ Start the tour again** ([AboutPanel.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/ui/AboutPanel.java#L203-L235), noted in comment on [ProfilePanel.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/ui/ProfilePanel.java#L69)).
- **Why it matters:** Criterion 4 of the Defense Rubric (*Documentation — consistent with code*, 20 pts) checks that docs match actual software behavior.
- **How to improve:** Update lines 43 and 50 of `JAVA-README.md` (or verbally note during Q&A if asked about tour length that the tour was expanded to cover individual subsections on every page).

---

### Finding 2 — Unsalted Single-Pass SHA-256 Password Hashing
- **Classification:** **Security Limitation / Recommendation (`CONFIRMED`)**
- **Evidence:** [PasswordUtil.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/util/PasswordUtil.java#L57-L78) (`MessageDigest.getInstance("SHA-256")` with no salt and 1 iteration).
- **Why it matters:** Identical passwords produce identical hashes in `users.password_hash` and can be cracked rapidly offline with GPUs/rainbow tables if `data/jeepsync.db` is copied.
- **How to improve:** Switch to `PBKDF2WithHmacSHA256` (`javax.crypto.SecretKeyFactory`) with a random 16-byte salt per user and `100,000+` iterations stored as `salt:hash`.

---

### Finding 3 — Internet Dependency for Account Creation & Email Edits
- **Classification:** **Availability Trade-Off / Recommendation (`CONFIRMED`)**
- **Evidence:** [EmailCode.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/service/EmailCode.java#L36-L37,L149-L151) (`PROJECT_URL` and `PUBLISHABLE_KEY` are hardcoded non-empty strings) + [LoginFrame.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/ui/LoginFrame.java#L455-L460).
- **Why it matters:** If the defense classroom has **no Wi-Fi / internet** (or Supabase rate-limits the shared publishable key), **existing accounts and Guest mode work 100% offline**, **but creating a brand-new account live during the demo will fail with `Answer.OFFLINE`** (*"Couldn't reach the email service..."*)!
- **How to prepare / improve:**
  - *For your live defense demo:* **Pre-create your demo Commuter, Driver, and Owner accounts beforehand** while online (or keep mobile hotspot ready for live registration!).
  - *Architectural improvement:* Load Supabase credentials from an external `.properties` file or provide an explicit offline/local-demo mode toggle.

---

### Finding 4 — `"Lipa City"` (`0 km`) Displayed in Matrix Table but Excluded from Stop Dropdowns
- **Classification:** **Minor Functional Asymmetry (`CONFIRMED`)**
- **Evidence:** [RouteData.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/service/RouteData.java#L19-L25,L70-L80) (`STOPS[0] = "Lipa City"`, while `getStops()` loops `for (int i = 1; i < STOPS.length; i++)`).
- **Why it matters:** Users see `"Lipa City"` (and the `17 km` `₱40.00 / ₱32.00` fare in `Tanauan → Lipa` view) on `DashboardPanel`, yet cannot choose `"Lipa City"` in `FareCalculatorPanel` or `TripViewerPanel` (max selectable ride is `Sabang ↔ Tanauan` = `16 km`, `₱38.00 / ₱30.50`).
- **How to improve:** Either include `STOPS[0]` (`"Lipa City"`) in `getStops()` so full `17 km` terminal-to-terminal trips can be selected, or label `"Lipa City (0 km Reference Origin)"` clearly on the matrix.

---

### Finding 5 — `DailyReport` Totals Active Ledger Records Without Filtering by `LocalDate.now()`
- **Classification:** **Workflow Assumption / Design Limitation (`CONFIRMED`)**
- **Evidence:** [ReportViewer.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/service/ReportViewer.java#L275-L279,L288-L292) passes `getTrips()` and `getExpenses()` directly into `new DailyReport(...)` without filtering `trip.getRecordedAt().toLocalDate().equals(LocalDate.now())` or `expense.isToday()`.
- **Why it matters:** If a driver forgets to click **Clear All Trips** and delete old expenses at the start of a new day, yesterday's un-cleared trips and expenses remain included in today's `DailyReport` and Owner fleet view (even though `ExpenseManager.getTodayExpenses()` *does* filter by `isToday()` on `ExpenseViewerPanel`!).
- **How to improve:** Filter `buildTodayReport()` and `buildJeepneyReport()` to `LocalDate.now()` (or add a Date Picker on `ReportViewerPanel` so drivers/owners can inspect any historical date without deleting old trips!).

---

### Finding 6 — Email Typo & Gmail Rule Checks Missing on Profile Email Edit
- **Classification:** **Minor Validation Inconsistency (`CONFIRMED`)**
- **Evidence:** `UserManager.checkNewAccount()` ([UserManager.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/service/UserManager.java#L212-L220)) runs `EmailCheck.of(mail, this)` to catch `TYPO` (`gmial.com`) and `GMAIL_RULES`, whereas `UserManager.checkProfile()` (`lines 290–304`) only runs `validateEmail(mail)` and duplicate-email check.
- **Why it matters:** Editing an email on `ProfilePanel` to `ab@gmail.com` or `juan@gmial.com` passes local validation and unnecessarily triggers a network OTP attempt.
- **How to improve:** Call the same `EmailCheck.of(mail, this)` check inside `UserManager.checkProfile()`.

---

### Finding 7 — Static Singleton State, Single-Machine SQLite & No Multi-Step Delete Transaction
- **Classification:** **Scalability & Maintainability Trade-Offs / Recommendations (`CONFIRMED`)**
- **Evidence:**
  - `JeepSyncSystem` holds all state in `static` fields (`JeepSyncSystem.java:34-60`), coupling UI panels directly to global state.
  - `JeepSyncSystem.deleteAccount()` (`lines 202–248`) runs multiple separate `storage.deleteAll` / `storage.delete` / `storage.update` calls across separate JDBC connections rather than wrapping the whole cascade in one SQL transaction (and `Table.java:226-245` defines no SQL `FOREIGN KEY`s).
  - `DatabaseStore` opens a new `Connection` per CRUD operation and loads all users/saved reports/account trips into memory ($O(N)$ linear search in `TripManager`/`ExpenseManager`).
- **Why it matters:** Totally fast and reliable for **hundreds or low thousands of records on one desktop computer**, but wouldn't scale to tens of thousands of historical records or real-time multi-device syncing between a driver's terminal on the road and an owner's computer at home.
- **How to improve:** Add SQL `FOREIGN KEY ... ON DELETE CASCADE` and SQL `WHERE` / `INDEX` queries for large datasets, wrap multi-table operations in a single JDBC transaction, and introduce a shared client-server API/cloud database when moving to multi-device operations.

---

## 4. Knowledge Check
1. If the defense room has **no internet connection**, which exact feature of JeepSync will be blocked, and which features will still work 100% normally?
2. What happens in `ReportViewer` if a driver forgets to click **Clear All Trips** from yesterday before recording today's trips—and how would you improve that design?
3. What are the **actual** `AppTour` step counts in `AppTour.java` vs. what `JAVA-README.md` says?
