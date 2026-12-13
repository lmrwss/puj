# Execution Flow — Fare Calculation & Trip Fare Recording

> [!NOTE]
> **Static Source Model (`CONFIRMED`)**
> Traced from `FareCalculatorPanel.java:57-85`, `TripViewerPanel.java:135-142, 231-291`, `RouteData.java:19-144`, `Route.java:45-48`, `PassengerType.java:10-33`, and `TripManager.java:86-93`.

```mermaid
flowchart TD
    A["User selects Origin ('From'), Destination ('To'),\nand Passenger Type in FareCalculatorPanel or TripViewerPanel"] --> B["Dynamic Combo Filtering:\nTheme.setOptions() removes selected Origin\nfrom Destination dropdown so Origin != Destination"]
    B --> C["BasePanel.requireChoice() checks placeholders:\nThrows InvalidInputException('Please complete all fields.')\nif any dropdown is still on its placeholder"]
    C --> D["PassengerType.fromLabel(label)\nMaps 'Regular' -> REGULAR (discounted=false)\n'Student' / 'Senior Citizen' / 'PWD' -> (discounted=true)"]
    D --> E["RouteData.getDistance(origin, destination)\n1. from = indexOf(origin) in STOPS[0..17]\n2. to = indexOf(destination) in STOPS[0..17]\n3. Validates from >= 0, to >= 0, and from != to\n4. Returns km = Math.abs(to - from)"]
    E --> F["RouteData.calculateFare(origin, destination, type)\nLooks up row LIPA_TO_TANAUAN.get(km)\nCalls route.getFare(type):\ntype.isDiscounted() ? discountedFare : regularFare"]
    F --> G{"Which screen triggered the calculation?"}
    G -->|"FareCalculatorPanel"| H["Displays Format.peso(fare)\nand '<from> -> <to> · <km> km · Regular/Discounted fare'\n(Read-only calculation — nothing saved to DB)"]
    G -->|"TripViewerPanel -> Record Trip"| I["TripManager.addTrip(from, to, type)\n1. fare = RouteData.calculateFare(from, to, type)\n2. regularFare = RouteData.calculateFare(from, to) [overloaded]\n3. Creates TripRecord(nextId(), from, to, type, fare, regularFare, now)\n   where discount = Math.max(0, regularFare - fare)\n4. RecordManager.addRecord() saves to Storage (Table.TRIPS)"]
```

---

## Beginner Walkthrough of the Index-Distance Trick

Why doesn't JeepSync need GPS coordinates or complicated graph algorithms?
- Look at `RouteData.STOPS` (`RouteData.java:19-25`): the **18 stops** along the Tanauan–Lipa highway are stored in exact 1-kilometer order from `index 0` (`"Lipa City"`, `0 km`) through `index 1` (`"Sabang"`, `1 km`) up to `index 17` (`"Tanauan"`, `17 km`).
- Because each array index **is** the kilometer marker from Lipa City, the distance between any two stops is simply:
  $$\text{distance (km)} = |\text{index}(\text{to}) - \text{index}(\text{from})|$$
  Works identically in **both directions** (`Sabang -> Malvar Poblacion` is `|13 - 1| = 12 km`, and `Malvar Poblacion -> Sabang` is `|1 - 13| = 12 km`)!
- Then `LIPA_TO_TANAUAN.get(12)` retrieves the precomputed LTFRB row for `12 km`: **₱30.00 Regular** or **₱24.00 Discounted** (`Student`, `Senior Citizen`, `PWD`), and when recorded as a `TripRecord`, both `fare` (`24.00`) and `regularFare` (`30.00`) are stored so `trip.getDiscount()` (`6.00`) is preserved for the daily report!
