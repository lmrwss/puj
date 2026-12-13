# 11 — Reports, Boundary Settlement, and Tour History (Part K)

---

## 1. Simple Explanation
This module is the **financial heart of JeepSync**. At the end of a shift, both the **Driver** and the **Jeepney Owner** want one clear answer:
> *"Out of all the passenger fares collected today, after paying for diesel/expenses and paying the owner's fixed daily boundary fee, did the driver cover the boundary (`SETTLED`) or fall short (`UNSETTLED`), and how much take-home income does the driver keep?"*

---

## 2. Exact Boundary & Report Formulas (`CONFIRMED` — [DailyReport.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/model/DailyReport.java#L58-L186))

Every single formula in `DailyReport` (and `SavedReport.getDriverIncome()`, lines `102–115`) is directly verified in source code—zero invented formulas:

1. **Passenger Count (Total & By Type):**
   $$\text{Total Passengers} = \text{trips.size()}$$
   $$\text{Passengers}(\text{type}) = \text{count of trips where } \text{trip.getPassengerType()} == \text{type}$$
2. **Per-Trip Discount & Total Discounts Granted ([TripRecord.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/model/TripRecord.java#L88-L90)):**
   $$\text{Trip Discount} = \max(0,\; \text{regularFare} - \text{fare})$$
   $$\text{Total Discounts} = \sum \text{trip.getDiscount()}$$
   *(Important: Discounts are **informational**—`Total Collection` already sums the actual discounted `fare` paid by passengers, so `Total Discounts` is **NOT** subtracted a second time!)*
3. **Total Fare Collection & Operational Expenses:**
   $$\text{Total Collection} = \sum \text{trip.getFare()}$$
   $$\text{Total Expenses} = \sum \text{expense.getAmount()}$$
4. **Net Collection (`DailyReport.getNetCollection()`, line `164`):**
   $$\text{Net Collection} = \text{Total Collection} - \text{Total Expenses}$$
5. **Driver Income (`DailyReport.getDriverIncome()`, line `169`):**
   $$\text{Driver Income} = \text{Net Collection} - \text{Boundary Fee} = \text{Total Collection} - \text{Total Expenses} - \text{Boundary Fee}$$
6. **Settlement Status (`isSettled()` & `getStatus()`, lines `174, 184`):**
   - If $\text{Driver Income} \ge 0$ $\rightarrow$ **`"SETTLED"`** (`isSettled() == true`, green badge)
   - If $\text{Driver Income} < 0$ $\rightarrow$ **`"UNSETTLED"`** (`isSettled() == false`, red badge)
7. **Amount Short (`getAmountShort()`, line `179`):**
   $$\text{Amount Short} = \begin{cases} 0 & \text{if SETTLED } (\text{Driver Income} \ge 0) \\ -\text{Driver Income} & \text{if UNSETTLED } (\text{Driver Income} < 0) \end{cases}$$
8. **Owner's Combined Fleet Report ([ReportViewer.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/service/ReportViewer.java#L296-L329)):**
   - Each `Driver` who selected `owner` represents **1 `Jeepney`** (`new Jeepney(driver, owner)`).
   - Combined `allTrips` = union of all linked drivers' trips; `allExpenses` = union of all linked drivers' expenses (with `" (" + driverName + ")"` appended to each description!).
   - **Combined Boundary Fee** (`line 324`):
     $$\text{Combined Boundary Fee} = \text{owner.getBoundaryFee()} \times \text{jeepneys.size()}$$
   - `settledJeepneys` = count of individual jeepney reports where `report.isSettled() == true`!

---

## 3. Worked Numerical Examples (Ready for the Panel Whiteboard!)

### Example A — Single Driver Shift (`SETTLED`)
Suppose Driver `@juan` drives for Owner `@maria` whose boundary fee is **`₱1,000.00`**:
- **Trips recorded:**
  - 40 Regular passengers (`Sabang → Malvar Poblacion`, `12 km`, `₱30.00` each) = `₱1,200.00` (discount `₱0.00`)
  - 25 Student passengers (`Tanauan → Malvar Poblacion`, `4 km`, `₱11.25` each vs `₱14.00` regular) = `₱281.25` (discount $25 \times 2.75 = \text{₱68.75}$)
  - 10 Senior Citizen passengers (`Sabang → Tanauan`, `16 km`, `₱30.50` each vs `₱38.00` regular) = `₱305.00` (discount $10 \times 7.50 = \text{₱75.00}$)
- **Totals:**
  - `Total Passengers` = $40 + 25 + 10 =$ **`75`**
  - `Total Collection` = $1,200.00 + 281.25 + 305.00 =$ **`₱1,786.25`**
  - `Discounts Granted` = $0 + 68.75 + 75.00 =$ **`₱143.75`**
  - `Operational Expenses` (Diesel `₱450.00` + Car Wash `₱50.00`) = **`₱500.00`**
  - `Net Collection` = $1,786.25 - 500.00 =$ **`₱1,286.25`**
  - `Boundary Fee` = **`₱1,000.00`**
  - `Driver Income` = $1,286.25 - 1,000.00 =$ **`₱286.25`** ($\ge 0$)
  - `Amount Short` = **`₱0.00`** $\rightarrow$ Status: **`SETTLED`**!

### Example B — Rainy / Low-Turnout Shift (`UNSETTLED`)
Same `₱1,000.00` boundary and `₱500.00` diesel expense, but `Total Collection` is only **`₱1,320.00`**:
- `Net Collection` = $1,320.00 - 500.00 =$ **`₱820.00`**
- `Driver Income` = $820.00 - 1,000.00 =$ **`-₱180.00`** ($< 0$, displayed in **red** in `ReportViewerPanel.java:410`!)
- `isSettled()` = **`false`** $\rightarrow$ Status: **`UNSETTLED`**
- `Amount Short` = $-(-180.00) =$ **`₱180.00`** (*"Short by ₱180.00"*).

---

## 4. Boundary Fee Ownership Rules (`CONFIRMED` — [ReportViewer.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/service/ReportViewer.java#L81-L155))

How does `ReportViewer.getBoundaryFee()` decide the fee, and who is allowed to edit it?
1. **Viewer is `Owner`:** Uses `owner.getBoundaryFee()` (default `₱1,000.00`); **editable** by the Owner (updating it immediately updates every linked driver's live report!).
2. **Viewer is `Driver` linked to a registered `Owner`:** Looks up `users().findOwner(driver.getOwnerUsername())` and uses **that Owner's `boundaryFee`**; the fee text box is **read-only (`editable = false`, gray background)** because only the Owner sets their boundary!
3. **Viewer is `Driver` who picked `"Other owner (not in JeepSync)"` (`ownerUsername = "other"`):** Uses `driver.getOtherOwnerFee()` and makes the fee box **editable** so drivers whose real-life jeepney owner has no JeepSync account can still enter their daily boundary!
4. **Viewer is `Driver` with no owner chosen yet (`ownerUsername = ""`):** Displays `Owner.DEFAULT_BOUNDARY_FEE` (`₱1,000.00`), read-only until an owner option is selected.
5. **Viewer is `Guest`:** Uses `guest.getBoundaryFee()` (`₱1,000.00`), **editable in RAM** to test settlements, discarded on logout.

---

## 5. Saved Reports (`SavedReport`) & 41-Column Receipt Generation (`CONFIRMED`)

- **Receipt Formatting ([ReportGenerator.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/service/ReportGenerator.java#L18-L106)):**
  - `generateTextReport(DailyReport)` formats a 41-character monospaced receipt (`===...===` borders, centered `"JEEPSYNC DAILY REPORT"`, `"Tanauan - Lipa Route"`, `FARE COLLECTION` by passenger type, `OPERATIONAL EXPENSES`, and `BOUNDARY SETTLEMENT`).
  - Shown inside modal [ReportDialog.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/ui/ReportDialog.java) (`JTextArea` with `Font.MONOSPACED`), where any role can click **Export to File** to save `JeepSync_Report_YYYY-MM-DD.txt`.
- **Submitting / Saving Today's Report ([ReportViewer.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/service/ReportViewer.java#L348-L401)):**
  - **Only Drivers** have the **Save Today's Report** button (`ReportViewerPanel.java:268, 641`).
  - Creates a `SavedReport` snapshot containing summary numbers **and the full `reportText`**, generating reference code `JS-YYYYMMDD-XXXX` (e.g., `JS-20261213-4821` using `BASIC_ISO_DATE` + last 4 digits of `id`, [SavedReport.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/model/SavedReport.java#L118-L124)).
  - **One Saved Report Per Driver Per Day:** If the driver already saved a report today (`hasSavedReportToday()`), `ReportViewerPanel.saveTodayReport()` asks *"You already saved a report today. Replace it with the latest figures?"* and `JeepSyncSystem.saveReport(replaced, saved)` runs SQL `UPDATE` instead of creating duplicates!
  - Because `SavedReport` stores a **snapshot**, the driver can then click **Clear All Trips** to prepare for tomorrow without erasing historical saved reports!

> [!IMPORTANT]
> **Critical Operational Nuance (`CONFIRMED` — `ReportViewer.java:275-279`):**
> `buildTodayReport()` passes `JeepSyncSystem.getTripManager().getTrips()` and `getExpenseManager().getExpenses()`—meaning **Today's Report aggregates all active trips and expenses currently in the driver's working list** (it does NOT filter `trips` or `expenses` by `LocalDate.now()`). In JeepSync's workflow, the driver saves their report at end-of-shift and clears the active working ledger before the next day's shift.

---

## 6. Clarifying `FinishedTour` ("Tour Completion and History") (`CONFIRMED`)

> [!CAUTION]
> **Don't Confuse `FinishedTour` with a Jeepney Road Trip!**
> In JeepSync's codebase, [FinishedTour.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/model/FinishedTour.java) (`finished_tours` SQLite table / `data/tours.txt`) records **whether a user account has completed or skipped the interactive onboarding UI App Tour (`AppTour.java`)**, storing `(username, finished_on)`!
> - First sign-in: `JeepSyncSystem.hasFinishedTour(user)` is `false` $\rightarrow$ `AppTour` opens automatically.
> - Finishing or confirming Skip calls `JeepSyncSystem.finishTour(user)` (`lines 318–335`), inserting `(username, LocalDate.now())` into `finished_tours` so future sign-ins go straight to the Dashboard.
> - Users can replay the tour anytime via **About $\rightarrow$ Start the tour again** (`AboutPanel.java:203-235`).

---

## 7. Knowledge Check
1. Why isn't `Discounts Granted` subtracted from `Total Collection` when computing `Net Collection`?
2. On an Owner's combined report with **3 linked drivers** and an Owner boundary fee of **`₱1,100.00`**, what is the combined boundary fee, and can the combined report be `UNSETTLED` even if 2 of the 3 drivers are individually `SETTLED`? *(Yes—if the 3rd driver's shortfall is larger than the first 2 drivers' combined driver income!)*
3. What is stored in the `finished_tours` database table, and why is a `Guest` never inserted into `finished_tours`?
