# 09 — Trip Management (Part I)

---

## 1. Simple Explanation
During a jeepney shift, every passenger who boards and pays is logged as one **Trip Record** (`From`, `To`, `Passenger Type`, and automatic `Fare`). The **Trip Viewer** (`TripViewerPanel` + `TripDialog` + `TripManager` + `RecordManager<TripRecord>`) gives drivers a live digital conductor's logbook:
- **Live Fare Preview** updates automatically as dropdowns change before clicking **Record Trip**.
- **Summary Cards** at the top show **Total Passengers** and **Total Collection** in real time.
- **Search, Type Filter, and 6 Sort Modes** (including **route matrix order** from Sabang to Tanauan, not just A–Z!) let drivers find or audit rides instantly.
- **Edit Selected** (or double-click row), **Delete Selected**, and **Clear All Trips** keep the shift ledger accurate, while every change is written immediately to SQLite (and rolled back in RAM if the disk write fails).

---

## 2. Classes & Key Responsibilities (`CONFIRMED`)

| Class | Package | Exact Role |
|---|---|---|
| [TripRecord.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/model/TripRecord.java) | `jeepsync.model` | Immutable domain object (`implements Storable`) holding `id`, `origin`, `destination`, `passengerType`, `fare`, `regularFare`, `recordedAt`, plus thread-safe `synchronized nextId()` / `rememberId(id)` |
| [RecordManager.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/service/RecordManager.java) | `jeepsync.service` | Abstract generic superclass `RecordManager<T extends Storable>` managing the `ArrayList<T> records`, `load()`, `addRecord()`, `replaceRecord()`, `removeRecord()`, `removeAllRecords()`, guest `isTemporary()`, and failure rollback |
| [TripManager.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/service/TripManager.java) | `jeepsync.service` | Concrete `RecordManager<TripRecord>` implementing `table() -> Table.TRIPS`, `parse()`, `addTrip()`, `updateTrip()`, `deleteTrip()`, `clearTrips()`, overloaded `search()`, `sort()` (`SortOption` enum), `getTotalPassengers()`, `getTotalCollection()` |
| [TripViewerPanel.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/ui/TripViewerPanel.java) | `jeepsync.ui` | Swing module screen with summary cards, Record Passenger Trip form + live preview, search/filter/sort toolbar, read-only `JTable`, and Edit/Delete/Clear All buttons |
| [TripDialog.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/ui/TripDialog.java) | `jeepsync.ui` | Modal `JDialog` (`ModalityType.APPLICATION_MODAL`) opened via `TripDialog.edit(parent, trip)` to modify an existing trip while preserving its original `id` and `recordedAt` timestamp |

---

## 3. Code Walkthrough of Important Algorithms (`CONFIRMED`)

### A. Monotonic Unique Trip IDs ([TripRecord.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/model/TripRecord.java#L11,L44-L55))
```java
private static long lastId = System.currentTimeMillis();

private static synchronized long nextId() {
    return ++lastId;
}

private static synchronized void rememberId(long id) {
    if (id > lastId) {
        lastId = id;
    }
}
```
- **Why not just `System.currentTimeMillis()`?** If two trips are created within the same millisecond, `System.currentTimeMillis()` would produce duplicate IDs! Seeding `lastId` with the current epoch millisecond and using `++lastId` + `rememberId(id)` when loading saved rows guarantees every new `TripRecord` gets a strictly increasing unique `long id`, even across restarts.

### B. Linear Search + Passenger Type Filter ([TripManager.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/service/TripManager.java#L151-L175))
- `search(String text, PassengerType type)` iterates through `records()` ($O(N)$ linear scan) and keeps a trip when:
  1. `query.isEmpty()` **OR** `trip.getOrigin().toLowerCase().contains(query)` **OR** `trip.getDestination().toLowerCase().contains(query)`, **AND**
  2. `type == null` (*"All passenger types"*) **OR** `trip.getPassengerType() == type`.
- **Important UI Detail (`TripViewerPanel.java:325-328`):** Searching or filtering changes which rows are displayed in `shown` / `JTable` (and updates `"Showing 3 of 12 trips"`), while the top summary cards (`Total Passengers` and `Total Collection`) deliberately keep showing the **full shift totals** (`manager.getTotalPassengers()`, `manager.getTotalCollection()`)!

### C. Route-Aware `Comparator` Sorting ([TripManager.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/service/TripManager.java#L26-L46,L178-L225))
Look at the default sort mode `SortOption.FROM_MATRIX` (`lines 186–200`):
```java
Comparator<TripRecord> byFrom =
        Comparator.comparingInt(trip -> RouteData.getStopOrder(trip.getOrigin()));
Comparator<TripRecord> byTo =
        Comparator.comparingInt(trip -> RouteData.getStopOrder(trip.getDestination()));
...
case FROM_MATRIX:
    comparator = byFrom.thenComparing(byTo)
            .thenComparing(TripRecord::getPassengerType)
            .thenComparing(byTime);
```
- Instead of sorting stop names alphabetically (`"Balete"` before `"City Hall"` before `"Sabang"`), `RouteData.getStopOrder(stop)` returns the stop's **physical highway order** (`Sabang = 1`, `City Hall = 2`, ..., `Tanauan = 17`)!
- Ties are broken by destination highway order $\rightarrow$ `PassengerType` declaration order (`Regular`, `Student`, `Senior Citizen`, `PWD` — because Java `Enum` implements `Comparable` by ordinal!) $\rightarrow$ recording timestamp (`byTime`).
- The other 5 sort modes are `TO_MATRIX`, `NEWEST` (`byTime.reversed()`), `OLDEST` (`byTime`), `FARE_HIGH`, and `FARE_LOW`, applied via `Collections.sort(list, comparator)`.

---

## 4. Complete End-to-End Trace: Recording a Passenger Trip (`CONFIRMED`)

Suppose signed-in Driver `@juan` selects `Current Location = "Sabang"`, `Destination = "Malvar Poblacion"`, `Passenger Type = "Student"`, and clicks **Record Trip**:

1. **Live Preview (`TripViewerPanel.updatePreview()`, lines `231–259`):**
   - As `@juan` selects the third dropdown, `ActionListener` calls `RouteData.calculateFare("Sabang", "Malvar Poblacion", STUDENT)` $\rightarrow$ displays **`₱24.00`** (`12 km · Discounted fare`) in the preview box *before* saving.
2. **Button Click & UI Validation (`TripViewerPanel.recordTrip()`, lines `262–291`):**
   - `requireChoice(...)` confirms none of the 3 combo boxes is still on its placeholder.
   - Calls `JeepSyncSystem.getTripManager().addTrip("Sabang", "Malvar Poblacion", PassengerType.STUDENT)`.
3. **Service Calculation (`TripManager.addTrip()`, lines `86–93`):**
   - Computes `fare = 24.00` and `regularFare = 30.00` (via overloaded `RouteData.calculateFare(origin, destination)`).
   - Constructs `new TripRecord("Sabang", "Malvar Poblacion", STUDENT, 24.0, 30.0)` with `id = nextId()` and `recordedAt = LocalDateTime.now()`.
   - Calls inherited `RecordManager.addRecord(trip)` (`RecordManager.java:74-88`).
4. **Persistence & Rollback Guard (`RecordManager.addRecord()` $\rightarrow$ `DatabaseStore.insert()`):**
   - Appends `trip` to `records` `ArrayList`.
   - Since `@juan` is not a Guest (`!isTemporary()`), calls `storage.insert(Table.TRIPS, "juan", trip)`.
   - `DatabaseStore.insert()` opens `data/jeepsync.db`, prepares:
     `INSERT INTO trips (username, id, origin, destination, passenger_type, fare, regular_fare, recorded_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?)`
     binds `"juan"`, `id` (`BIGINT`), `"Sabang"`, `"Malvar Poblacion"`, `"Student"`, `24.0` (`DOUBLE`), `30.0` (`DOUBLE`), `2026-12-13T...`, and runs `executeUpdate()`.
   - *(If `SQLException` occurred, `DatabaseStore` throws `DataStorageException`, `RecordManager` executes `records.remove(trip)` so RAM matches disk, and `TripViewerPanel` shows `"The trip could not be saved..."` in red!)*
5. **UI Refresh (`TripViewerPanel.java:275-281`):**
   - Resets `origin` and `passengerType` dropdowns to placeholders for the next rider, calls `updateTable()` (re-running search, sort, `JTable` rebuild, and updating `Total Passengers` / `Total Collection`), and displays green feedback: `"Trip recorded: Sabang → Malvar Poblacion, Student, ₱24.00."`

---

## 5. How Editing & Deleting Map Between `JTable` and `TripManager` (`CONFIRMED`)
Notice a clever UI detail in `TripViewerPanel`:
- Column `0` (`#`) displays row numbers `1, 2, 3...`, **not** the internal 13-digit `trip.getId()`!
- How does `editSelected()` or `deleteSelected()` know which `TripRecord` you clicked even after searching or re-sorting the table?
- `TripViewerPanel` maintains `private final List<TripRecord> shown = new ArrayList<>();` (`line 68`) in exact 1-to-1 row alignment with `model` (`ReadOnlyTableModel`)! When row `r` is selected in `JTable`, `shown.get(r)` retrieves the exact `TripRecord` object, reads `trip.getId()`, and passes that immutable `id` to `TripDialog.edit(...)` $\rightarrow$ `updateTrip(id, ...)` or `deleteTrip(id)`!

---

## 6. Knowledge Check
1. When editing an existing trip in `TripDialog`, which two fields of `TripRecord` are **preserved** unchanged, and which fields are recalculated? *(Check `TripManager.updateTrip`, lines `105–109`!)*
2. Why does `TripViewerPanel` keep a `List<TripRecord> shown` alongside `ReadOnlyTableModel`? What bug would happen if `deleteSelected()` deleted `records().get(table.getSelectedRow())` directly when a search filter or sort is active?
3. What happens when a Driver clicks **Clear All Trips**—does it delete other drivers' trips in the `trips` SQLite table, or only the signed-in driver's trips? Why? *(Check `Table.TRIPS.deleteAllSql()`!)*
