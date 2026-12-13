# 04 — Startup and Authentication (Part D)

*(Pair with [startup-flow.md](./diagrams/startup-flow.md) and [authentication-flow.md](./diagrams/authentication-flow.md).)*

---

## 1. Simple Explanation
When you double-click `run.bat`, JeepSync performs a **pre-flight checklist** before showing any window:
1. Sets up colors, fonts, and the `₱` peso symbol (`Theme.install()`).
2. Opens the SQLite database `data/jeepsync.db` (or switches to backup `.txt` files if the JDBC driver is missing) and loads saved users, reports, and tour history (`JeepSyncSystem.start()`).
3. Opens the **Welcome / Sign-In window** (`LoginFrame`), where you can **Sign In**, **Create Account** (with live password checks, email typo detection, and a 6-digit email verification code), or **Continue as Guest**.
4. Once authenticated, closes `LoginFrame` and opens `MainFrame` tailored to your role!

---

## 2. The 10-Step Startup-to-Dashboard Execution Trace (`CONFIRMED`)

| Step | What Happens | Exact Class, Method & Lines | Key Implementation Detail |
|---|---|---|---|
| **1. App Starts** | JVM launches `jeepsync.Main` with `bin;lib\*` on classpath | [run.bat](file:///d:/puj/PUJ%20-%20Copy/run.bat#L29) | Compiles `src/` into `bin/` first if run via batch file |
| **2. `main` Executes** | Entry point starts on the main JVM thread | [Main.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/Main.java#L21-L24) | Immediately delegates to `SwingUtilities.invokeLater(() -> { ... })` |
| **3. Swing EDT Init** | Lambda begins executing on the **Event Dispatch Thread** | [Main.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/Main.java#L24) | Guarantees thread-safe Swing component creation |
| **4. Theme Init** | Sets cross-platform Look & Feel, 14pt font (`Segoe UI`/`Poppins`/`Arial`), white defaults, and currency symbol (`₱` vs `"PHP "`) | [Theme.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/ui/Theme.java#L105-L141) (`Theme.install()`) | Checks `base.canDisplay('\u20B1')` and calls `Format.setCurrencySymbol(...)` |
| **5. System Init** | Initializes storage, creates `UserManager`, loads users, saved reports, and finished tours | [JeepSyncSystem.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/service/JeepSyncSystem.java#L70-L78) (`JeepSyncSystem.start()`) | If `DataStorageException` occurs during loading, `Main.java:31-36` shows a warning `JOptionPane` |
| **6. Storage Init** | Loads `org.sqlite.JDBC`, creates `data/jeepsync.db` & 5 tables, runs `ALTER TABLE` column checks, imports `data/*.txt` if DB is empty; falls back to `TextFileStore` on error | [JeepSyncSystem.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/service/JeepSyncSystem.java#L85-L107) (`chooseStorage()`), [DatabaseStore.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/data/DatabaseStore.java#L64-L116) (`open()`) | If fallback occurred, `Main.java:39-44` displays a one-time `"Saving to text files"` dialog |
| **7. Login Window** | Constructs `LoginFrame` (`620×860`, centered) with 4 swappable panels (`welcomeBox`, `signInBox`, `registerBox`, `codeBox`), starting on `welcomeBox` | [Main.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/Main.java#L46), [LoginFrame.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/ui/LoginFrame.java#L94-L122) | Clicking `"Sign In"` calls `showSignIn()` (`LoginFrame.java:577-582`), setting `signInButton` as Enter-key default |
| **8. Credentials Entered** | User types username and password (with `"Show"`/`"Hide"` toggle via `field.setEchoChar`) and presses Enter or clicks `"Sign In"` | [LoginFrame.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/ui/LoginFrame.java#L190-L215), [Theme.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/ui/Theme.java#L584-L618) | Triggers `LoginFrame.signIn()` (`lines 220–234`) |
| **9. Authentication** | Trims & lowercases username, looks up in `usersByUsername` `HashMap`, hashes typed password with SHA-256, compares 64-char hex hashes | [UserManager.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/service/UserManager.java#L243-L256) (`login()`), [PasswordUtil.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/util/PasswordUtil.java#L57-L78) (`hash()`) | Throws `AuthenticationException("Username does not exist.")` or `("Incorrect password.")` on mismatch |
| **10. Session & Main UI** | Sets `currentUser`, loads user's `TripManager` & `ExpenseManager`, opens `MainFrame(user)` (`1320×860`) on `DASHBOARD`, offers `AppTour`, disposes `LoginFrame` | [LoginFrame.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/ui/LoginFrame.java#L242-L261) (`openMainWindow()`), [JeepSyncSystem.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/service/JeepSyncSystem.java#L147-L179) (`signIn()`), [MainFrame.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/ui/MainFrame.java#L57-L96) | Sidebar & `CardLayout` only instantiate panels in `user.getAllowedModules()` |

---

## 3. Deep Dive: Registration, Live Validation & Email OTP (`CONFIRMED`)

### A. All Validation Rules Checked in `UserManager.checkNewAccount()` ([UserManager.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/service/UserManager.java#L197-L240))
1. **Structured Name (`PersonName` + `validateName`):**
   - **Last Name** required; **First Name** required; **Middle Initial** optional, cleaned of dots/spaces and uppercased (`"d." -> "D"`), must match `\p{L}{0,2}` (0 to 2 Unicode letters).
2. **Email Shape, Uniqueness, Typo & Gmail Rules (`validateEmail` + `EmailCheck.of`):**
   - Must match `^[^\s@]+@[^\s@]+\.[^\s@]+$`.
   - Must not already belong to another user (`findUserByEmail`, case-insensitive).
   - **Provider Typo Check ([EmailCheck.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/service/EmailCheck.java#L105-L134,L159-L186)):** Uses a **Damerau-Levenshtein dynamic-programming edit distance** (insert, delete, substitute, or swap two adjacent letters, threshold `< 3`) against popular domains (`gmail.com`, `yahoo.com`, `outlook.com`, `hotmail.com`, `icloud.com`). Typing `juan@gmial.com` shows a clickable `"Did you mean juan@gmail.com?"` link in `LoginFrame` after a 600ms debounce timer!
   - **Gmail-Specific Rules (`gmailProblem`, lines `137–156`):** If the domain is `gmail.com` or `googlemail.com`, the local part can only contain `[A-Za-z0-9.]`, cannot start/end with `.` or contain `..`, must be at least 6 chars, and at most 30 non-dot chars.
3. **Username Rules:**
   - Must match `^[A-Za-z0-9_]{3,20}$` (3–20 letters, digits, or underscores, no spaces).
   - Cannot equal `"Guest"` (case-insensitive) and cannot already exist in `usersByUsername`.
4. **Password Complexity (`PasswordUtil.validate`, [PasswordUtil.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/util/PasswordUtil.java#L16-L54)):**
   - Live feedback via `PasswordRulesBox`: (1) `>= 8` chars, (2) uppercase `[A-Z]`, (3) lowercase `[a-z]`, (4) digit `\d`, (5) special char `[@$!%*?&]`. Must also match `Confirm Password`.
5. **Role Selection:** Must be `"Commuter"`, `"Driver"`, or `"Owner"` (Guests cannot register).

### B. Background Email OTP Verification (`EmailCode` + `EmailCodeBox`)
- Because `EmailCode.PROJECT_URL` and `EmailCode.PUBLISHABLE_KEY` are configured (`EmailCode.java:36-37`), `EmailCode.isSetUp()` returns `true`.
- `LoginFrame.register()` switches to `codeBox` (`EmailCodeBox.start()`), which spawns a daemon worker thread (`"JeepSync email code"`, [EmailCodeBox.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/ui/EmailCodeBox.java#L320-L346)) so the Swing window stays responsive while `EmailCode.send(email)` sends `POST /auth/v1/otp`.
- A `DigitsOnly` `DocumentFilter` restricts the input box to digits (up to 12 chars, stripping spaces when pasting `"123 456"`), and a 1-second Swing `Timer` counts down the 60-second resend cooldown (`Resend code in 0:59`).
- When the user clicks **Verify & Create Account**, `EmailCode.check(email, code)` calls `POST /auth/v1/verify`. Only on `Answer.RIGHT` does `LoginFrame.codeConfirmed()` call `UserManager.register()`, insert the hashed account into SQLite, and return to **Sign In** with the username pre-filled!
- *(The exact same `EmailCodeBox` is reused inside `NewEmailDialog` when a signed-in user changes their email on `ProfilePanel`!)*

---

## 4. Guest Session Mechanics (`CONFIRMED`)
Clicking **Continue as Guest** (`LoginFrame.continueAsGuest()`, line `237`) creates `new Guest()`:
- `JeepSyncSystem.signIn(guest)` (`lines 152–156`) sees `user.isGuest() == true` and creates `new TripManager()` and `new ExpenseManager()` using their no-arg constructors (`storage = null`, so `isTemporary() == true`).
- Every CRUD call in `RecordManager` checks `if (!isTemporary())` before touching `storage`, so Guests can add/edit/delete trips and expenses freely in RAM without ever writing to `jeepsync.db`.
- `Guest.toFields()` explicitly throws `UnsupportedOperationException("Guest accounts are never saved.")` as a hard safety guard.

---

## 5. Defense Relevance & Knowledge Check

### Why the Panel Asks About This
Authentication is the **first thing the panel watches you demo**. They often test invalid inputs (wrong password, weak password, duplicate username, `gmial.com`) and ask how passwords and background threads work.

### Knowledge Check
1. After completing **Create Account**, does JeepSync log you straight into the Dashboard, or send you back to Sign In? When does the `AppTour` first appear?
2. Why does `EmailCodeBox` run `codes.send(mail)` inside a `new Thread(...)` and then wrap the UI callback in `SwingUtilities.invokeLater(...)`? What would happen if `HttpURLConnection` ran directly on the button's `ActionListener` thread when internet is slow (15-second timeout)?
3. Why does `UserManager` store users in **both** an `ArrayList<User>` (`users`) and a `HashMap<String, User>` (`usersByUsername`)?
