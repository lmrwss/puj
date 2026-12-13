# 08 — Fare Calculation & Route Matrix (Part H)

*(Pair with [fare-calculation-flow.md](./diagrams/fare-calculation-flow.md).)*

---

## 1. Simple Explanation
Along the **Tanauan–Lipa** jeepney route, fares depend on two things:
1. **How many kilometers (`km`) you ride** (the first **4 km** cost the minimum base fare; every additional kilometer adds to the fare).
2. **Your passenger category** (**Regular** pays full fare; **Student**, **Senior Citizen**, and **PWD** receive the regulated LTFRB ~20% discounted fare, rounded to the nearest `₱0.25`).

Instead of guessing distances or risking floating-point rounding bugs, JeepSync orders the **18 official route landmarks** (`0 km` to `17 km`) inside an array where **each stop's index equals its kilometer post from Lipa City**, computes `km = |toIndex - fromIndex|`, and looks up the exact official LTFRB fare pair in `RouteData.FARES`.

---

## 2. Complete Verified 18-Stop Tanauan–Lipa Matrix (`CONFIRMED` — [RouteData.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/service/RouteData.java#L19-L35))

| Index / KM (`Lipa → Tanauan`) | Stop Name (`RouteData.STOPS[i]`) | Reverse KM (`Tanauan → Lipa`) | Regular Fare (`FARES[km][0]`) | Discounted Fare (`FARES[km][1]`) | Discount Saved (`regular - discounted`) |
|:---:|---|:---:|---:|---:|---:|
| `0` | **Lipa City** *(0 km Matrix Origin)* | `17` | `0.00` *(at 0 km)* / `₱40.00` *(at 17 km)* | `0.00` / `₱32.00` | `₱8.00` *(at 17 km)* |
| `1` | **Sabang** | `16` | **₱14.00** *(1 km)* | **₱11.25** *(1 km)* | `₱2.75` |
| `2` | **City Hall** | `15` | **₱14.00** *(2 km)* | **₱11.25** *(2 km)* | `₱2.75` |
| `3` | **Marawoy** | `14` | **₱14.00** *(3 km)* | **₱11.25** *(3 km)* | `₱2.75` |
| `4` | **Balete Junction** | `13` | **₱14.00** *(4 km)* | **₱11.25** *(4 km)* | `₱2.75` |
| `5` | **Inosluban School** | `12` | **₱16.00** *(5 km)* | **₱12.75** *(5 km)* | `₱3.25` |
| `6` | **Inosluban PKI** | `11` | **₱18.00** *(6 km)* | **₱14.50** *(6 km)* | `₱3.50` |
| `7` | **Bugtong** | `10` | **₱20.00** *(7 km)* | **₱16.00** *(7 km)* | `₱4.00` |
| `8` | **San Andres** | `9` | **₱22.00** *(8 km)* | **₱17.50** *(8 km)* | `₱4.50` |
| `9` | **Payapa Burol** | `8` | **₱24.00** *(9 km)* | **₱19.25** *(9 km)* | `₱4.75` |
| `10` | **Payapa Labac** | `7` | **₱26.00** *(10 km)* | **₱20.75** *(10 km)* | `₱5.25` |
| `11` | **Luta Sur** | `6` | **₱28.00** *(11 km)* | **₱22.50** *(11 km)* | `₱5.50` |
| `12` | **Luta Norte** | `5` | **₱30.00** *(12 km)* | **₱24.00** *(12 km)* | `₱6.00` |
| `13` | **Malvar Poblacion** *(Campus area!)* | `4` | **₱32.00** *(13 km)* | **₱25.50** *(13 km)* | `₱6.50` |
| `14` | **San Pioquinto** | `3` | **₱34.00** *(14 km)* | **₱27.25** *(14 km)* | `₱6.75` |
| `15` | **Darasa Burol** | `2` | **₱36.00** *(15 km)* | **₱28.75** *(15 km)* | `₱7.25` |
| `16` | **Darasa Labac** | `1` | **₱38.00** *(16 km)* | **₱30.50** *(16 km)* | `₱7.50` |
| `17` | **Tanauan** | `0` | **₱40.00** *(17 km)* | **₱32.00** *(17 km)* | `₱8.00` |

> [!TIP]
> **Understand the Pattern Behind `RouteData.FARES`!**
> - **1 km to 4 km (Minimum Base Fare):** Regular = **`₱14.00`**; Discounted = **`₱11.25`** ($14.00 \times 0.80 = 11.20$, rounded to nearest quarter-peso `₱11.25`).
> - **Each km above 4 km (`5 km` to `17 km`):** Regular adds **`+₱2.00/km`**:
>   $$\text{Regular}(d) = 14.00 + 2.00 \times (d - 4) \quad \text{for } d \ge 4$$
>   And Discounted is $80\%$ of Regular rounded to the nearest `₱0.25` (e.g., at `5 km`: $16 \times 0.80 = 12.80 \rightarrow \text{₱12.75}$; at `6 km`: $18 \times 0.80 = 14.40 \rightarrow \text{₱14.50}$). Storing the exact LTFRB lookup table in `FARES[][]` guarantees 100% regulatory compliance with official taripa sheets!

---

## 3. Code Walkthrough: Classes & Methods Involved (`CONFIRMED`)

1. **[PassengerType.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/model/PassengerType.java#L10-L33):**
   - Enum constants: `REGULAR("Regular", false)`, `STUDENT("Student", true)`, `SENIOR_CITIZEN("Senior Citizen", true)`, `PWD("PWD", true)`.
   - Notice all three special categories (`STUDENT`, `SENIOR_CITIZEN`, `PWD`) have `discounted = true` and pay the exact same discounted column (`FARES[km][1]`), while remaining distinct enum constants so `DailyReport` can break down passenger counts and discounts **per category**!
2. **[Route.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/model/Route.java#L7-L53):**
   - Represents one row of the fare matrix (`destination`, `kilometer`, `regularFare`, `discountedFare`).
   - `getFare(PassengerType type)` (`line 46`): `return type.isDiscounted() ? discountedFare : regularFare;`
   - `hasFare()` (`line 51`): `return kilometer > 0;` (used by `DashboardPanel.fillMatrix()` to show `"-"` at `0 km`).
3. **[RouteData.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/service/RouteData.java#L46-L144):**
   - `buildMatrix(boolean reversed)` (`lines 46–58`): Prebuilds `LIPA_TO_TANAUAN` (`0 km = Lipa City` $\rightarrow$ `17 km = Tanauan`) and `TANAUAN_TO_LIPA` (`0 km = Tanauan` $\rightarrow$ `17 km = Lipa City`).
   - `getDistance(String origin, String destination)` (`lines 95–113`): Finds array indices via `indexOf` (case-insensitive), throws `InvalidInputException` if either stop is unknown or `from == to`, and returns `Math.abs(to - from)`.
   - `calculateFare(origin, destination, type)` (`lines 116–124`): Validates `type != null`, computes `km = getDistance(origin, destination)`, and returns `LIPA_TO_TANAUAN.get(km).getFare(type)`.
   - Overloaded `calculateFare(origin, destination)` (`lines 127–131`): Calls `calculateFare(origin, destination, PassengerType.REGULAR)`—used by `TripManager` to record `regularFare` alongside the actual `fare` paid!
4. **[FareCalculatorPanel.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/ui/FareCalculatorPanel.java#L57-L85):**
   - When the user picks `From`, `origin`'s `ActionListener` calls `Theme.setOptions(destination, "Select Destination", RouteData.getStops(), Theme.valueOf(origin))` to dynamically remove the chosen origin stop from the `To` dropdown so the user cannot pick the same stop twice!

---

## 4. Two Step-by-Step Worked Examples (`CONFIRMED` Source Values)

### Worked Example 1 — BatStateU Malvar Student Commute (Short Ride $\le 4\text{ km}$)
- **Input:** `From = "Tanauan"`, `To = "Malvar Poblacion"`, `Passenger Type = "Student"`
1. `PassengerType.fromLabel("Student")` $\rightarrow$ `PassengerType.STUDENT` (`isDiscounted() == true`).
2. `RouteData.indexOf("Tanauan")` $\rightarrow$ `17`; `RouteData.indexOf("Malvar Poblacion")` $\rightarrow$ `13`.
3. `RouteData.getDistance("Tanauan", "Malvar Poblacion")` $\rightarrow$ `Math.abs(13 - 17) = 4 km`.
4. `LIPA_TO_TANAUAN.get(4)` $\rightarrow$ row 4 (`regularFare = 14.00`, `discountedFare = 11.25`).
5. `route.getFare(PassengerType.STUDENT)` $\rightarrow$ **`₱11.25`**.
6. If recorded as a `TripRecord` by a driver: `fare = 11.25`, `regularFare = 14.00`, and `trip.getDiscount() = 14.00 - 11.25 = ₱2.75`.
7. UI displays: **`₱11.25`** and `"Tanauan → Malvar Poblacion · 4 km · Discounted fare"`.

### Worked Example 2 — Long Multi-Municipality Regular Ride ($> 4\text{ km}$)
- **Input:** `From = "City Hall"` (Lipa), `To = "Darasa Burol"` (Tanauan), `Passenger Type = "Regular"`
1. `PassengerType.fromLabel("Regular")` $\rightarrow$ `PassengerType.REGULAR` (`isDiscounted() == false`).
2. `RouteData.indexOf("City Hall")` $\rightarrow$ `2`; `RouteData.indexOf("Darasa Burol")` $\rightarrow$ `15`.
3. `RouteData.getDistance("City Hall", "Darasa Burol")` $\rightarrow$ `Math.abs(15 - 2) = 13 km`.
4. `LIPA_TO_TANAUAN.get(13)` $\rightarrow$ row 13 (`regularFare = 32.00`, `discountedFare = 25.50`).
5. `route.getFare(PassengerType.REGULAR)` $\rightarrow$ **`₱32.00`**, `trip.getDiscount() = ₱0.00`.

---

## 5. Crucial Source Nuance to Know for Your Defense! (`CONFIRMED`)

Look closely at [RouteData.getStops()](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/service/RouteData.java#L70-L80):
```java
// STOPS[0] is Lipa City, the 0 km start of the matrix
for (int i = 1; i < STOPS.length; i++) {
    stops.add(STOPS[i]);
}
```
- `STOPS` has **18 elements** (`index 0 = "Lipa City"` through `index 17 = "Tanauan"`), and the `DashboardPanel` matrix displays all 18 rows (`0 km` to `17 km`, where `17 km` is `₱40.00 / ₱32.00`).
- However, `RouteData.getStops()` intentionally starts its loop at **`i = 1` (`"Sabang"`)**, returning **17 selectable stops** (`Sabang` through `Tanauan`) to match the web version's stop dropdowns!
- **Result:** In `FareCalculatorPanel`, `TripViewerPanel`, and `TripDialog`, `"Lipa City"` does not appear in the `From` or `To` combo boxes—so the longest trip selectable in the UI dropdowns is `Sabang ↔ Tanauan` (`|17 - 1| = 16 km`, **`₱38.00` Regular / `₱30.50` Discounted**), even though `RouteData.calculateFare("Lipa City", "Tanauan", ...)` supports `"Lipa City"` (`17 km = ₱40.00 / ₱32.00`) in code! If a sharp panelist notices `"Lipa City"` in the Dashboard table and tries to pick it in Fare Calculator, you can explain the exact `for (int i = 1; ...)` line immediately!

---

## 6. Knowledge Check
1. Why does `RouteData.getDistance("Sabang", "Malvar Poblacion")` give the exact same distance as `RouteData.getDistance("Malvar Poblacion", "Sabang")`?
2. Why does `TripRecord` store **both** `fare` and `regularFare` instead of only `fare`?
3. What is the fare for a **Senior Citizen** riding from **Marawoy** (`index 3`) to **Luta Norte** (`index 12`)? Show every step! *(Check: `|12 - 3| = 9 km` $\rightarrow$ row 9 $\rightarrow$ `₱19.25` discounted vs. `₱24.00` regular, discount = `₱4.75`!)*
