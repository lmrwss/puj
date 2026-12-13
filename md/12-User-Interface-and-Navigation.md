# 12 — User Interface and Navigation (Part L)

---

## 1. Simple Explanation
Think of `MainFrame` as a **binder notebook with tab dividers**:
- The **left blue sidebar** holds the tab buttons (`Dashboard`, `Fare Calculator`, `Trip Viewer`, etc.)—showing *only* the tabs your role is allowed to open, with the active tab highlighted in **JeepSync Yellow (`#FCD116`)**.
- The **right white page area** uses Swing's **`CardLayout`**—like a stack of index cards where only one card is visible on top at any moment. Clicking a sidebar button brings that module's card to the top and calls `refresh()` so its numbers and tables are always up to date!

---

## 2. Core Swing Components & Where JeepSync Uses Them (`CONFIRMED`)

| Swing Class / Interface | Role in Swing | Exact JeepSync Usage |
|---|---|---|
| **`JFrame`** | Top-level OS desktop window with title bar, icon, minimize/close | `LoginFrame` (auth window) and `MainFrame` (authenticated workspace) |
| **`JPanel`** | Container grouping child components inside a window | `BasePanel` (and all 7 module pages), `StackPanel`, `PasswordRulesBox`, `Theme.card()` |
| **`JDialog`** | Pop-up secondary window (`APPLICATION_MODAL` blocks parent until closed) | `TripDialog`, `ExpenseDialog`, `ReportDialog`, `NewEmailDialog` |
| **`JScrollPane` + `Scrollable`** | Adds vertical scrollbar when content exceeds window height | Wraps every `BasePanel` in `MainFrame` (`BasePanel.getScrollableTracksViewportWidth() == true` forces width to match window!) and wraps `JTable`s (`Theme.scrollTable()`) |
| **`JTable` + `DefaultTableModel`** | Grid table displaying rows and columns | `ReadOnlyTableModel` (`isCellEditable -> false`) + custom `HeaderRenderer`, `CellRenderer`, and `StatusRenderer` (colors `"SETTLED"` green, `"UNSETTLED"` red) in `Theme.java:800-863` |
| **`JComboBox<E>`** | Drop-down selection menu | Route direction, stops (`From`/`To` with `"jeepsync.placeholder"` client property in `Theme.combo()`), passenger types, sort modes, payment methods, owner selector |
| **`JTextField` & `JPasswordField`** | Single-line text & masked password inputs | Styled via `Theme.styleInput()`; `Theme.passwordWithToggle()` embeds a `"Show"`/`"Hide"` `JToggleButton` calling `setEchoChar()`; `EmailCodeBox` attaches a `DigitsOnly` `DocumentFilter` |
| **`JFileChooser`** | Native file save dialog | Exporting `.csv` in `ExpenseViewerPanel.exportCsv()` and `.txt` in `ReportDialog.export()` |
| **`JOptionPane`** | Standard modal warning/confirmation alert | Confirming trip/expense/report/account deletion, tour skip, and startup storage warnings |
| **`JComponent` + `Graphics2D`** | Custom 2D vector drawing (`paintComponent`) | `Avatar` (antialiased red circle with centered user initials) and `AppTour` (glass-pane spotlight cutout using `Area` subtraction, animated `Tween` pointer, and completion confetti!) |

---

## 3. Layout Managers Used & Why (`CONFIRMED`)

JeepSync does **not** hardcode fragile pixel `(x, y)` coordinates on regular screens (so windows resize cleanly from `1100×680` up to full screen):
1. **`CardLayout` ([MainFrame.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/ui/MainFrame.java#L43-L44,L78,L177)):** Manages switching among the allowed module `JScrollPane`s in `O(1)` via `cardLayout.show(pages, module.name())`. *(Note: `LoginFrame` swaps its 4 centered boxes via `page.removeAll(); page.add(box); page.revalidate(); page.repaint();` inside a centering `GridBagLayout` at `LoginFrame.java:614-620`.)*
2. **`BorderLayout` (`MainFrame`, `BasePanel`, `Theme.card`, `Theme.passwordWithToggle`):** Places the 250px blue sidebar at `BorderLayout.WEST` and the stretching page container at `BorderLayout.CENTER`; pins `BasePanel`'s vertical `body` to `BorderLayout.NORTH` so short pages stay neatly top-aligned.
3. **`GridBagLayout` (`StackPanel`, `TripViewerPanel` toolbar, `ReportViewerPanel` settlement lines, `LoginFrame` centering):**
   - Look at [StackPanel.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/ui/StackPanel.java#L16-L70): Wraps each stacked row inside `FitToWidth` (which overrides `getPreferredSize()` to return `width = 0`), preventing `GridBagLayout`'s classic Swing pitfall where one wide table causes the entire layout to collapse to minimum sizes on smaller monitors!
4. **`GridLayout` (`Dashboard`/`Trip`/`Expense`/`Report` stat cards, `Profile` 2-column row, `About` 2- & 3-column feature grids):** Divides a row into equal-width cards (`new GridLayout(2, 3, 20, 20)` for the 6 Report Viewer stat cards).
5. **`FlowLayout` (button bars, badges, module chips, brand logo row):** Aligns buttons neatly left, center, or right with horizontal spacing.
6. **`null` (Absolute) Layout — Used ONLY on `AppTour` Glass Pane (`AppTour.java:236`):** Justified because the glass pane animates floating tooltip coordinates (`tipX`, `tipY`) dynamically next to whichever underlying component is spotlighted.

---

## 4. Navigation, `EnumMap`, and the `Refreshable` Lifecycle (`CONFIRMED`)

Look at [MainFrame.showModule(SystemModule module)](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/ui/MainFrame.java#L169-L182):
```java
public void showModule(SystemModule module) {
    if (!user.canAccess(module)) {
        throw new AccessDeniedException(user.getRole() + " accounts cannot open " + module + ".");
    }

    currentModule = module;
    panels.get(module).refresh();
    cardLayout.show(pages, module.name());

    for (Map.Entry<SystemModule, JButton> entry : menuButtons.entrySet()) {
        styleMenuButton(entry.getValue(), entry.getKey() == module);
    }
}
```
- **Why `refresh()` runs BEFORE `cardLayout.show(...)`?**
  Suppose a Driver records 3 trips on `Trip Viewer` and 1 diesel expense on `Expense Viewer`, then clicks `Report Viewer` in the sidebar. Because `showModule(REPORT_VIEWER)` calls `panels.get(REPORT_VIEWER).refresh()` right before displaying the card, `ReportViewerPanel.refresh()` calls `viewer.buildTodayReport()` and recalculates all 6 stat cards, settlement lines, and passenger-type totals immediately—**zero stale data between tabs!**

---

## 5. Event-Driven Programming: Complete UI $\rightarrow$ Business Logic $\rightarrow$ Database Trace (`CONFIRMED`)

Let's trace what happens when Owner `@maria` types `"1200"` into `Fixed Daily Boundary Fee (PHP)` on `Report Viewer` and presses **Enter** (or clicks **Update Boundary Fee**):

1. **Swing Event Fired on EDT:** `feeField`'s `ActionListener` (`ReportViewerPanel.java:216`) invokes `updateBoundaryFee()` (`lines 595–625`).
2. **UI Guard & Pre-check:** Calls `ReportViewer.parseFee("1200")` (`1200.0`). Checks if `fee == viewer.getBoundaryFee()` (if unchanged, shows gray info `"No change..."` and skips DB write!).
3. **UI $\rightarrow$ Service Call:** Calls `viewer.setBoundaryFee("1200")` ([ReportViewer.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/service/ReportViewer.java#L114-L155)).
4. **Service Authorization & State Mutation:**
   - Verifies `canChangeBoundaryFee()` (throws `AccessDeniedException` if disallowed).
   - Saves `oldFee = owner.getBoundaryFee()`, updates `owner.setBoundaryFee(1200.0)`, and calls `JeepSyncSystem.getUserManager().saveChanges(owner)`.
5. **Service $\rightarrow$ Data Layer (`UserManager.saveChanges` $\rightarrow$ `DatabaseStore.update`):**
   - Calls `storage.update(Table.USERS, null, owner, owner)`.
   - `owner.toFields()` serializes the updated `1200.0` fee; `Table.USERS.toColumns()` maps it to column `boundary_fee` (`REAL`).
   - `DatabaseStore.update()` executes `UPDATE users SET role = ?, ..., boundary_fee = ?, ... WHERE username = ?` via `PreparedStatement`. *(If `SQLException` occurs, `ReportViewer` restores `owner.setBoundaryFee(oldFee)` in RAM!)*
6. **UI Refresh & User Feedback:** `ReportViewerPanel` calls `refresh()` (recomputing every linked jeepney's settlement against the new `₱1,200.00` boundary!) and calls `Theme.success(feeMessage, "Boundary fee updated to ₱1,200.00. Today's settlement has been recalculated.")`.

---

## 6. Consistent Design System (`Theme.java`) (`CONFIRMED`)
- **Brand Palette (Philippine Flag / PUJ Heritage):** `BLUE` (`#0038A8`), `RED` (`#CE1126`), `YELLOW` (`#FCD116`), `NAVY` (`#1D2C57`), `GREEN` (`#198754`).
- **Centralized Feedback Helpers:** `Theme.success()` (green), `Theme.error()` (red), `Theme.info()` (gray), `Theme.clear()`, plus `BasePanel.showPageError()` (top red banner when storage reads fail).
- **Safe HTML Word-Wrapping (`Theme.html()` + `Theme.setNote()`):** Escapes `&`, `<`, `>` before wrapping multi-line notes in `<html><div style='width:...px'>`, scaling pixel width by `/ 1.3f` (`Theme.java:195`) to compensate for Swing's CSS-px scaling quirk.

---

## 7. Knowledge Check
1. What is the difference between a `JFrame`, a `JPanel`, and a `JDialog` in JeepSync? Give one real class of each.
2. Why does `BasePanel` implement `javax.swing.Scrollable` and return `true` from `getScrollableTracksViewportWidth()` (`BasePanel.java:135`)?
3. How does `AppTour` know which exact Swing button or table on a page to highlight with its spotlight? *(Hint: look for `AppTour.mark(component, "...")` and `putClientProperty`!)*
