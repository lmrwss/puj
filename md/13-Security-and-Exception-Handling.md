# 13 — Security and Exception Handling (Part M)

> [!IMPORTANT]
> **How to Win Trust from a Technical Panelist:**
> Never exaggerate a student project's security! If a panelist asks *"Is your password hashing secure for production?"*, saying *"Yes, SHA-256 is unbreakable!"* loses points immediately. Saying *"We hashed passwords with SHA-256 so plain-text passwords are never stored in `jeepsync.db`, AND we recognize that unsalted single-pass SHA-256 is vulnerable to fast GPU brute-force and rainbow tables—so for production we would upgrade to salted `PBKDF2WithHmacSHA256` or `bcrypt`"* earns top marks!

---

## 1. Custom Exception Hierarchy & Error Handling Design (`CONFIRMED`)

JeepSync defines **4 domain-specific exceptions** in `jeepsync.exception`:

| Exception Class | Extends | Checked or Unchecked? | When Thrown | Where Caught & User Experience |
|---|---|---|---|---|
| [InvalidInputException.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/exception/InvalidInputException.java) | `Exception` | **Checked** | Empty fields, bad email/username, weak password, negative/NaN amounts, identical origin & destination | Caught in UI forms (`LoginFrame`, `ProfilePanel`, `FareCalculatorPanel`, `TripViewerPanel`, `TripDialog`, `ExpenseDialog`, `ReportViewerPanel`) $\rightarrow$ shown inline via red `Theme.error(...)` |
| [AuthenticationException.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/exception/AuthenticationException.java) | `Exception` | **Checked** | Non-existent username or wrong password in `UserManager.login()` | Caught in `LoginFrame.signIn()` (`line 230`) $\rightarrow$ shown in red under the password field |
| [DataStorageException.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/exception/DataStorageException.java) | `Exception` | **Checked** *(chains `Throwable cause`)* | Missing JDBC JAR, `SQLException`, `IOException`, or failed directory creation | Caught in `JeepSyncSystem.chooseStorage()` (triggers `.txt` fallback!), `RecordManager` / `UserManager` / `ReportViewer` (triggers RAM rollback!), and UI panels (shows warning dialog or red message) |
| [AccessDeniedException.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/exception/AccessDeniedException.java) | `RuntimeException` | **Unchecked** | Disallowed role calling `MainFrame.showModule()`, `new ReportViewer()`, `setBoundaryFee()`, `chooseOwner()`, `saveTodayReport()`, `deleteReport()`, or Guest calling `UserManager.requireAccount()` | Acts as a **programming-contract guard** (`AccessDeniedException.java:7-8`): UI already hides disallowed buttons, so reaching it signals a bug or illegal call |

### Why Checked vs. Unchecked Was Chosen Well
- **Recoverable conditions** (`InvalidInputException`, `AuthenticationException`, `DataStorageException`) are **checked exceptions**: the Java compiler *forces* every caller to either handle them (`try-catch`) or declare `throws`, guaranteeing disk/SQL errors and bad user inputs are never silently ignored.
- **Corrupted single-row resilience:** When loading saved records at startup (`UserManager.createUser()`, `TripManager.parse()`, `ExpenseManager.parse()`, `JeepSyncSystem.loadSavedReports()`, `loadFinishedTours()`), malformed lines catch `NumberFormatException | DateTimeParseException | ArrayIndexOutOfBoundsException` and **skip only the damaged row** so one corrupted line never locks out the entire application!

---

## 2. Honest Security Evaluation Matrix (`CONFIRMED`)

### A. Password Hashing & Credential Storage ([PasswordUtil.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/util/PasswordUtil.java#L57-L78))
- **What IS implemented (`CONFIRMED`):**
  - Strong 5-rule password policy (`>= 8` chars, upper, lower, digit, `[@$!%*?&]`).
  - Passwords are hashed using `MessageDigest.getInstance("SHA-256")` over UTF-8 bytes into a 64-character lowercase hex string; **plain-text passwords are never saved** in `users` or `users.txt`.
- **Honest Cryptographic Limitations (`CONFIRMED` Weakness):**
  1. **No Per-User Cryptographic Salt:** Two users who pick the same password (`JeepSync@123`) produce the **exact same 64-char SHA-256 hash** in `users.password_hash`, making identical passwords immediately visible and enabling precomputed **rainbow table** attacks.
  2. **No Adaptive Key Stretching (Too Fast):** SHA-256 is a general-purpose digest designed to run billions of times per second on modern GPUs, making offline dictionary/brute-force attacks against a stolen `data/jeepsync.db` very fast.
  3. **Non-constant-time comparison & `String` password handling:** `user.getPasswordHash().equals(PasswordUtil.hash(password))` uses `String.equals`, and UI forms convert `JPasswordField.getPassword()` (`char[]`) into `new String(...)` (which remains in JVM memory until garbage collection).
- **Recommended Upgrade (`RECOMMENDATION`):** Use Java's built-in `javax.crypto.SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")` with a 16-byte `SecureRandom` per-user salt and `>= 100,000` iterations (requires **zero external JARs**!), or `bcrypt` / `Argon2id`.

### B. SQL Injection Protection ([DatabaseStore.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/data/DatabaseStore.java#L148-L265), [Table.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/data/Table.java#L261-L312))
- **Status: `CONFIRMED` — Properly Implemented!**
- Every user-supplied value (`username`, `full_name`, `description`, `amount`, `report_text`, etc.) is bound via **`PreparedStatement` `?` placeholders** (`setString`, `setLong`, `setDouble`).
- What about table and column names concatenated in `Table.java` (e.g., `"SELECT " + String.join(", ", columns) + " FROM " + tableName`)? Those strings come **100% from hardcoded `private final` constants inside the `Table` enum**—never from user input! Therefore, typing `' OR '1'='1` or `O'Brien; DROP TABLE users;--` into any text box is treated strictly as literal data and **cannot cause SQL injection**.

### C. Pipe-File Injection & Swing HTML Injection Protection (`CONFIRMED`)
- **Pipe-File Delimiter Escaping ([TextFileStore.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/data/TextFileStore.java#L267-L287)):** Typing `|` or `\` inside a name or expense description escapes them as `\|` and `\\`, preventing field-shifting attacks in fallback `.txt` files!
- **Swing HTML Escaping ([Theme.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/ui/Theme.java#L209-L215)):** Swing `JLabel` interprets strings starting with `<html>` as HTML. `Theme.html()` escapes `&`, `<`, and `>` before inserting user emails or error messages into HTML labels, preventing broken UI rendering or HTML tag injection.

### D. Sensitive Information & External API Keys (`CONFIRMED`)
- **Supabase Publishable Key ([EmailCode.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/service/EmailCode.java#L36-L37)):**
  - `PROJECT_URL` and `PUBLISHABLE_KEY` (`sb_publishable_...`) are hardcoded in `EmailCode.java`.
  - As noted in `EmailCode.java:33`, this is Supabase's **public client key** (NOT the privileged `service_role` secret key), and Supabase is only used to dispatch/verify OTP emails. Still, hardcoding endpoint configuration in source means rotation requires recompiling, and local verification trusts the client JVM's in-memory `Answer.RIGHT` return value (standard for a local-only desktop app, whereas a multi-user client-server system would verify tokens on a backend server).
- **Username Enumeration on Login ([UserManager.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/service/UserManager.java#L247-L253)):**
  - `login()` throws distinct messages: `"Username does not exist."` vs. `"Incorrect password."`—helpful UX for a classroom OOP project, though security-hardened systems use a generic `"Invalid username or password"` plus login rate-limiting/lockout (currently no failed-login lockout exists on `LoginFrame`).
- **CSV Formula Injection (`PARTIALLY CONFIRMED` — `ExpenseManager.java:245`):**
  - `csvValue()` properly escapes double quotes (`"` $\rightarrow$ `""`), though an expense description starting with `=`, `+`, `-`, or `@` is not prefixed with an apostrophe for spreadsheet formula sanitization (`RECOMMENDATION`).

---

## 3. Summary Categorization Table (Memorize This for Defense!)

| Category | Specific Items in JeepSync |
|---|---|
| **Implemented Controls (`CONFIRMED`)** | `PreparedStatement` `?` parameterization across all SQL CRUD; 5-rule password policy; SHA-256 non-plaintext storage; `TextFileStore` delimiter escaping (`\|`, `\\`); `Theme.html()` tag escaping; 3-layer role checks (`MainFrame` + `ReportViewer` + `UserManager`); email OTP ownership check (`EmailCode`); password re-authentication before Change Password & Delete Account; automatic in-memory rollback on `DataStorageException`. |
| **Partially Implemented (`PARTIALLY CONFIRMED`)** | Password storage (hashed with SHA-256, but unsalted and unstretched); role enforcement (`TripManager`/`ExpenseManager` rely on `MainFrame` hiding their panels from Commuters/Owners rather than checking `currentUser` inside `addTrip()`); email typo/Gmail check (`EmailCheck.of` runs on Create Account, but `UserManager.checkProfile` only runs basic regex + uniqueness). |
| **Missing Protections (`NOT FOUND`)** | Per-user password salt & slow key derivation; failed-login rate limiting/lockout; encryption at rest for local `data/jeepsync.db`; SQL `FOREIGN KEY` constraints; CSV leading-`=` formula sanitization. |
| **Recommended Improvements (`RECOMMENDATION`)** | Upgrade `PasswordUtil.hash()` to salted `PBKDF2WithHmacSHA256`; enforce generic login error + brief cooldown after 5 failed attempts; move Supabase URL/key to an optional config file with an offline toggle; add SQL `FOREIGN KEY` & `UNIQUE` constraints. |

---

## 4. Knowledge Check
1. Why is `PreparedStatement` safe against SQL injection even if a user enters `juan'; DROP TABLE trips;--`?
2. State **two specific reasons** why plain SHA-256 is weaker than salted `PBKDF2` or `bcrypt` for storing passwords.
3. Trace what happens to the `ArrayList` in `RecordManager.addRecord()` when `storage.insert(...)` throws `DataStorageException`, and explain why that protects **data integrity**.
