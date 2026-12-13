# 07 — User Accounts, Roles, and Permissions (Part G)

---

## 1. Simple Explanation
JeepSync has **one abstract account template (`User`)** and **four concrete role types** (`Commuter`, `Driver`, `Owner`, `Guest`). Instead of scattering `if (role.equals("Driver"))` checks everywhere to build menus, each role object **carries its own badge and list of allowed rooms** (`getRole()` and `getAllowedModules()`).

---

## 2. Class Hierarchy & Polymorphic Design (`CONFIRMED`)

```mermaid
classDiagram
    class Storable {
        <<interface>>
        +toFields() String[]
    }
    class User {
        <<abstract>>
        -username : String
        -name : PersonName
        -email : String
        -passwordHash : String
        -createdAt : LocalDate
        +getRole()* String
        +getAllowedModules()* List~SystemModule~
        +canAccess(SystemModule) boolean
        +isGuest() boolean
        #getExtraFields() String[]
        +toFields() String[]
    }
    class Commuter {
        +getRole() "Commuter"
        +getAllowedModules() 4 modules
    }
    class Driver {
        +OTHER_OWNER : String = "other"$
        -ownerUsername : String
        -otherOwnerFee : double
        +getRole() "Driver"
        +getAllowedModules() 7 modules
        #getExtraFields() String[2]
    }
    class Owner {
        +DEFAULT_BOUNDARY_FEE : double = 1000.00$
        -boundaryFee : double
        +getRole() "Owner"
        +getAllowedModules() 5 modules
        #getExtraFields() String[1]
    }
    class Guest {
        -boundaryFee : double
        +getRole() "Guest"
        +getAllowedModules() 7 modules
        +isGuest() true
        +toFields() throws UnsupportedOperationException
    }

    Storable <|.. User
    User <|-- Commuter
    User <|-- Driver
    User <|-- Owner
    User <|-- Guest
```

### How `User.toFields()` Uses the Template Method Pattern (`CONFIRMED` — [User.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/model/User.java#L128-L155))
Every `User` saves:
1. **6 common fields:** `[role, username, fullName, email, passwordHash, createdAt]`
2. **Role-specific extra fields (`protected String[] getExtraFields()`):**
   - `Commuter` inherits `User.getExtraFields()` $\rightarrow$ `new String[0]` (0 extra fields $\rightarrow$ 9 total fields)
   - `Driver` overrides `getExtraFields()` ([Driver.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/model/Driver.java#L86-L88)) $\rightarrow$ `[ownerUsername, String.valueOf(otherOwnerFee)]` (2 extra fields $\rightarrow$ 11 total fields)
   - `Owner` overrides `getExtraFields()` ([Owner.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/model/Owner.java#L66-L68)) $\rightarrow$ `[String.valueOf(boundaryFee)]` (1 extra field $\rightarrow$ 10 total fields)
   - `Guest` overrides `toFields()` ([Guest.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/model/Guest.java#L57-L59)) to throw `UnsupportedOperationException` so a Guest can never be accidentally written to disk!
3. **3 structured name fields:** `[lastName, firstName, middleInitial]`

---

## 3. Role-by-Role Permissions & Capabilities (`CONFIRMED`)

| Capability | Commuter | Driver | Owner | Guest | Enforcing Class & Method |
|---|:---:|:---:|:---:|:---:|---|
| View Dashboard & Fare Matrix | Yes | Yes | Yes | Yes | `User.getAllowedModules()` |
| Use Fare Calculator | Yes | Yes | Yes | Yes | `User.getAllowedModules()` |
| Record / Edit / Delete Trips | No | Yes (Saved) | No | Yes (RAM only) | `Driver`/`Guest` modules + `JeepSyncSystem.signIn()` |
| Record / Edit / Delete / Export Expenses | No | Yes (Saved) | No | Yes (RAM only) | `Driver`/`Guest` modules + `JeepSyncSystem.signIn()` |
| Open Report Viewer | No | Yes | Yes | Yes | `ReportViewer` constructor (`line 43`) |
| Choose Jeepney Owner | No | **Yes (Only Driver)** | No | No | `ReportViewer.chooseOwner()` (`line 216`) |
| Edit Daily Boundary Fee | No | **Only if `"other"` owner** | **Yes** | **Yes (RAM)** | `ReportViewer.canChangeBoundaryFee()` (`lines 106–111`) |
| Save Daily Report (`SavedReport`) | No | **Yes (Only Driver)** | No | No | `ReportViewer.saveTodayReport()` (`lines 350–352`) |
| View / Delete Saved Reports | No | Own reports | Linked drivers' reports | None (`false`) | `ReportViewer.canSee()` & `deleteReport()` (`lines 426–444`) |
| Edit Profile / Change Password / Delete Account | Yes | Yes | Yes | **No** | `UserManager.requireAccount()` (`lines 487–492`) + `ProfilePanel:84-90` |

---

## 4. How JeepSync Prevents Unauthorized Access — AND Its Honest Security Limits (`CONFIRMED`)

> [!WARNING]
> **Critical Defense Rule:** Never claim to the panel that hiding sidebar buttons in Swing provides "complete security." Explain the **three in-app enforcement layers** AND acknowledge the **local desktop trust boundary**!

### What IS Enforced Inside the Application (3 Defense-in-Depth Layers)
1. **Layer 1 — UI Construction Omission ([MainFrame.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/ui/MainFrame.java#L68-L80,L206-L212)):**
   - `MainFrame` loops over `user.getAllowedModules()`. Disallowed panels (for example, `TripViewerPanel` and `ReportViewerPanel` for a `Commuter`) are **not even instantiated** in `panels` or added to `CardLayout`, and no sidebar buttons exist for them.
2. **Layer 2 — Navigation Guard ([MainFrame.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/ui/MainFrame.java#L169-L173)):**
   - Even if code called `mainFrame.showModule(SystemModule.REPORT_VIEWER)` programmatically for a Commuter, line `171` checks `if (!user.canAccess(module))` and throws `AccessDeniedException`.
3. **Layer 3 — Service-Layer Method Guards ([ReportViewer.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/service/ReportViewer.java) & [UserManager.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/service/UserManager.java)):**
   - `new ReportViewer(viewer)` (`line 43`) checks `canAccess(viewer)` and throws `AccessDeniedException` if a `Commuter` or `null` user is passed.
   - `ReportViewer.setBoundaryFee()` (`line 116`) throws `AccessDeniedException` if a Driver linked to a registered JeepSync Owner tries to override that Owner's fee.
   - `ReportViewer.chooseOwner()` (`line 216`) and `saveTodayReport()` (`line 350`) throw `AccessDeniedException` for non-Drivers (including Guests and Owners).
   - `ReportViewer.deleteReport()` (`line 442`) checks `canSee(report)` so Driver A can only delete Driver A's reports, and Owner X can only delete reports where `ownerUsername` matches Owner X.
   - `UserManager.requireAccount(user)` (`line 487`) throws `AccessDeniedException` if a Guest reaches `checkProfile()`, `changePassword()`, or `checkPassword()`.
   - **Per-Account Data Isolation:** `JeepSyncSystem.signIn(user)` (`lines 158–159`) binds `TripManager` and `ExpenseManager` exclusively to `user.getUsername()`, so `SELECT ... FROM trips WHERE username = ?` only loads that account's rows.

### What UI/Service Role Checks Do NOT Protect Against (Honest Local Desktop Reality)
1. **Direct Filesystem Access to `data/jeepsync.db`:** Because SQLite is an unencrypted local file on the computer's disk (not behind a remote backend API server), any person with Windows user access to the folder can open `data/jeepsync.db` with DB Browser for SQLite and read or modify rows directly—bypassing Java classes altogether.
2. **`TripManager` / `ExpenseManager` Instantiation:** Note that while `MainFrame` never gives `Commuter` or `Owner` a `TripViewerPanel`, `JeepSyncSystem.signIn()` (`lines 158–159`) still initializes empty `TripManager` and `ExpenseManager` objects for every signed-in registered user, and `TripManager.addTrip()` itself does not check `currentUser instanceof Driver` (relying on `MainFrame` not exposing `TripViewerPanel`). Mentioning this nuance shows true code-level mastery!

---

## 5. Account Lifecycle: Update Profile, Change Password & Cascade Account Deletion (`CONFIRMED`)

- **Edit Profile ([ProfilePanel.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/ui/ProfilePanel.java#L247-L295) $\rightarrow$ `UserManager.updateProfile()`):**
  - Validates `PersonName` and email uniqueness (`owner != null && owner != user`).
  - If `UserManager.isNewEmail(user, email)` is `true` and `EmailCode.isSetUp()`, opens modal `NewEmailDialog.confirm()` to verify a 6-digit OTP sent to the new address *before* mutating `user` or updating SQLite.
  - On `DataStorageException`, rolls back `user.setName(oldName)` and `user.setEmail(oldEmail)` in memory (`lines 283–284`)!
- **Change Password (`UserManager.changePassword()`, lines `312–342`):**
  - Verifies `currentPassword` hash, validates `newPassword` against all 5 `PasswordUtil` rules, ensures `newPassword` differs from `currentPassword`, checks `confirmPassword`, updates SQLite, and rolls back `oldHash` if saving fails.
- **Delete Account Cascade ([JeepSyncSystem.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/service/JeepSyncSystem.java#L202-L248) + [UserManager.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/service/UserManager.java#L367-L381)):**
  1. Confirms current password (`users.checkPassword(user, password)`).
  2. Deletes all user rows in `trips` and `expenses` (`storage.deleteAll(...)`).
  3. Loops backward through `SAVED_REPORTS`:
     - If the deleted user was the **Driver**, deletes all their `SavedReport`s.
     - If the deleted user was the **Owner**, **preserves** the driver's saved report history by replacing each report with an `unlinked` copy where `ownerUsername = ""` while keeping `ownerName` intact (`lines 223–235`)!
  4. Deletes the user's `FinishedTour` entry so a future account with the same username gets the onboarding tour again.
  5. In `users.removeAccount(user)`, if `user instanceof Owner`, resets every linked `Driver` back to `driver.chooseOwner("")` (`lines 371–377`), deletes the row from `users`, removes from `ArrayList` + `HashMap`, and calls `signOut()`.

---

## 6. Knowledge Check
1. What happens to Driver Juan's **saved reports** and **selected owner** if Owner Maria deletes her JeepSync account? Cite the exact methods responsible!
2. Can a Driver edit the **Fixed Daily Boundary Fee** box in `Report Viewer` when driving for a registered JeepSync Owner? Under what specific condition *can* a Driver type a custom boundary fee?
3. Explain the three layers inside JeepSync that stop a `Commuter` from accessing `ReportViewer`, and explain why a local desktop database still has an OS-level trust boundary.
