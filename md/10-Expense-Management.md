# 10 — Expense Management (Part J)

---

## 1. Simple Explanation
A jeepney driver does not keep 100% of passenger fares—during the day they spend cash or GCash on **diesel/fuel, vulcanizing, oil top-ups, or car wash**. Because operational expenses are deducted from total fare collections **before** paying the owner's boundary (`Net Collection = Total Collection - Operational Expenses`), JeepSync provides the **Expense Viewer** module (`ExpenseViewerPanel` + `ExpenseDialog` + `ExpenseManager` + `Expense`) to record, validate, search, sort, edit, delete, and export expenses to CSV.

---

## 2. Classes & Field Details (`CONFIRMED`)

### A. Domain Model — [Expense.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/model/Expense.java)
Each `Expense` object (`implements Storable`) encapsulates **6 immutable fields**:

| Field | Java Type | SQLite Column (`Table.EXPENSES`) | Source & Rules |
|---|---|---|---|
| `date` | `LocalDate` | `expense_date TEXT` | Set to `LocalDate.now()` on creation (`line 43`); read-only in `ExpenseDialog` (`line 50`); formatted as `"November 18, 2026"` via `getDateText()` |
| `description` | `String` | `description TEXT` | Required free-text description (e.g., `"Diesel refill - Petron"`, `"Tire patching"`). *(Note: An older version had a separate `category` field; `Table.EXPENSES.toColumns()` at [Table.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/data/Table.java#L99-L113) automatically drops field index 2 when loading legacy 7-field records!)* |
| `paymentMethod` | `String` | `payment_method TEXT` | Chosen from `Expense.PAYMENT_METHODS = { "Cash", "GCash", "Card" }` (`line 11`, default `"Cash"`) |
| `referenceNo` | `String` | `reference_no TEXT` *(Composite PK with `username`)* | Auto-generated sequentially as `"EXP-0001"`, `"EXP-0002"`, ... via `synchronized nextReferenceNo()` (`lines 53–55`), tracked across loads via `rememberReference()` (`lines 58–74`) |
| `amount` | `double` | `amount REAL` | Validated $> 0$, finite number via `ExpenseManager.parseAmount()` |
| `status` | `String` | `status TEXT` | Defaults to `DEFAULT_STATUS = "Recorded"` (`line 14`); preserved on updates; included in DB and CSV export (not shown as a separate column in the 5-column Swing `JTable`) |

---

## 3. Code Walkthrough: Validation, Totals, Search/Sort & CSV Export (`CONFIRMED`)

### A. Strict Amount & Description Validation ([ExpenseManager.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/service/ExpenseManager.java#L254-L289))
Look at `ExpenseManager.parseAmount(String text)`:
1. Rejects `null` or blank text $\rightarrow$ `InvalidInputException("Amount is required.")`.
2. Strips commas (`text.trim().replace(",", "")`) so typing `"1,250.50"` succeeds cleanly!
3. Catches `NumberFormatException` $\rightarrow$ `InvalidInputException("Invalid amount. Use numbers only, e.g. 250.50.")`.
4. Rejects special IEEE-754 strings `"NaN"` and `"Infinity"` (`Double.isNaN(amount) || Double.isInfinite(amount)` — an awesome edge-case check because `Double.parseDouble("NaN")` does NOT throw `NumberFormatException` in Java!).
5. Rejects zero or negative values (`if (amount <= 0)`) $\rightarrow$ `InvalidInputException("Amount must be greater than zero.")`.
6. `requireDescription(description)` trims whitespace and rejects empty descriptions.

### B. Daily vs. Total Expense Calculations (`lines 190–219`)
- **`getTotalExpenses()`:** Sums `expense.getAmount()` across **all** entries in `records()`—displayed as the big red number on the `Total Expenses` stat card (`ExpenseViewerPanel.java:183`) and used in `DailyReport`.
- **`getTodayExpenses()`:** Sums `expense.getAmount()` **only where `expense.isToday()` is `true`** (`LocalDate.now().equals(date)`, `Expense.java:112-114`)—displayed in the note underneath (`"Today ₱450.00"`, `ExpenseViewerPanel.java:184`).
- **`getTotalTransactions()`:** Returns `size()` (count of recorded expenses).

### C. Searching & 4-Mode Sorting (`lines 28–46, 140–184`)
- **`search(String text)`:** Case-insensitive substring linear search on `expense.getDescription()`.
- **`sort(List<Expense> list, SortOption option)`:**
  - `NEWEST` *(default)*: `Comparator.comparing(Expense::getDate).thenComparing(Expense::getReferenceNo).reversed()` — newest date first, breaking same-day ties by higher `EXP-XXXX` reference number!
  - `AMOUNT_HIGH`: Highest peso amount first.
  - `AMOUNT_LOW`: Lowest peso amount first.
  - `DESCRIPTION`: Alphabetical `A–Z` (`String.CASE_INSENSITIVE_ORDER`).

### D. Excel-Ready CSV Export (`exportToCsv(File file)`, `lines 226–247`)
```java
StringBuilder csv = new StringBuilder(
        "Date,Description,Payment Method,Reference No.,Amount,Status\n");
...
private static String csvValue(String value) {
    return "\"" + value.replace("\"", "\"\"") + "\"";
}
```
- Triggered from `ExpenseViewerPanel.exportCsv()` (`lines 264–296`), which opens a `JFileChooser` filtered to `*.csv` (default filename `Expense_Records.csv`, auto-appending `.csv` if omitted).
- Wraps text columns in double quotes and escapes internal quotes as `""` (standard CSV escaping so commas inside `"November 18, 2026"` or `"Diesel, oil"` never break Excel columns!), formats `Amount` to `%.2f`, and writes UTF-8 via `TextFileStore.writeTextFile(file, csv.toString())`.

---

## 4. Complete End-to-End Trace: Adding an Operational Expense (`CONFIRMED`)

Suppose Driver `@juan` clicks **`+ Add Expense`**, types `Description = "Diesel refill"`, selects `Payment Method = "Cash"`, types `Amount = "650"`, and clicks **`Save Expense`**:

1. **Modal Dialog Opens (`ExpenseViewerPanel.addExpense()` $\rightarrow$ `ExpenseDialog.addNew(this)`):**
   - `new ExpenseDialog(parent, null)` (`ExpenseDialog.java:42-91`) creates an `APPLICATION_MODAL` dialog titled `"Add New Expense"`, pre-fills read-only `Date` with today (`Format.longDate(LocalDate.now())`), and blocks `addNew()` on `dialog.setVisible(true)` until closed.
2. **Form Submission (`ExpenseDialog.save()`, lines `112–138`):**
   - Since `this.expense == null` (add mode, not edit mode), calls `JeepSyncSystem.getExpenseManager().addExpense("Diesel refill", "Cash", "650")`.
3. **Validation & Model Creation (`ExpenseManager.addExpense()`, lines `86–92`):**
   - `parseAmount("650")` $\rightarrow$ `650.0`.
   - `requireDescription("Diesel refill")` $\rightarrow$ `"Diesel refill"`.
   - `new Expense("Diesel refill", "Cash", 650.0)` chains to the 6-arg constructor with `LocalDate.now()`, `nextReferenceNo()` (e.g., `"EXP-0001"`), and `"Recorded"`.
4. **Generic Persistence (`RecordManager.addRecord()` $\rightarrow$ `DatabaseStore.insert()`):**
   - Adds to `records` `ArrayList`, then runs:
     `INSERT INTO expenses (username, expense_date, description, payment_method, reference_no, amount, status) VALUES (?, ?, ?, ?, ?, ?, ?)`
     binding `("juan", "2026-12-13", "Diesel refill", "Cash", "EXP-0001", 650.0, "Recorded")`.
   - If saving succeeds, `ExpenseDialog` sets `saved = true` and calls `dispose()`.
5. **Table & Stat Card Refresh (`ExpenseViewerPanel.java:213-216`):**
   - `ExpenseDialog.addNew(this)` returns `true` $\rightarrow$ `updateTable()` re-filters, re-sorts (`NEWEST` puts `EXP-0001` at row 1), updates `Total Expenses` (`₱650.00`), `Today ₱650.00`, `Total Transactions` (`1`), and shows `"Expense recorded."` in green.

---

## 5. Practical Worked Example
Suppose `@juan` logs three expenses:
1. `"Diesel morning"` — Cash — `₱500.00` (`EXP-0001`, today)
2. `"Tire air & patch"` — GCash — `₱120.00` (`EXP-0002`, today)
3. `"Car wash"` — Cash — `₱80.00` (`EXP-0003`, today)
- `getTotalTransactions()` = **`3`**
- `getTodayExpenses()` = $500 + 120 + 80 =$ **`₱700.00`**
- `getTotalExpenses()` = **`₱700.00`**
- If `@juan` edits `EXP-0002` in `ExpenseDialog` to `₱150.00`: `updateExpense("EXP-0002", ...)` keeps the original `date`, `"EXP-0002"`, and `"Recorded"` status, updates SQLite `WHERE username = 'juan' AND reference_no = 'EXP-0002'`, and `Total Expenses` updates to **`₱730.00`**.

---

## 6. Knowledge Check
1. How does `ExpenseDialog` handle **both** adding a new expense and editing an existing expense inside one class? *(Hint: check what `this.expense == null` controls in `ExpenseDialog.java`!)*
2. Why does `ExpenseManager.csvValue()` wrap `"November 18, 2026"` in double quotes when exporting to CSV? What would happen in Excel without those quotes?
3. Why did `ExpenseManager.parseAmount()` explicitly check `Double.isNaN(amount) || Double.isInfinite(amount)` after `Double.parseDouble()`?
