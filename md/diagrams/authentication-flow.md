# Execution Flow — Authentication, Registration (Email OTP), and Guest Session

> [!NOTE]
> **Static Source Model (`CONFIRMED`)**
> Traced from `LoginFrame.java:220-261, 429-540`, `EmailCodeBox.java:142-346`, `EmailCheck.java:63-186`, `EmailCode.java:172-249`, `UserManager.java:163-256`, `PasswordUtil.java:44-78`, `JeepSyncSystem.java:147-179`, and `MainFrame.java:57-105`.

## 1. Sign-In & Guest Access Sequence

```mermaid
sequenceDiagram
    actor U as User
    participant LF as LoginFrame
    participant UM as UserManager
    participant PU as PasswordUtil
    participant Sys as JeepSyncSystem
    participant TM as TripManager / ExpenseManager
    participant MF as MainFrame
    participant AT as AppTour

    alt Registered Account Sign-In
        U->>LF: Enters username & password, clicks "Sign In"
        LF->>UM: login(username, password)
        UM->>UM: findUser(username.trim().toLowerCase()) [HashMap O(1)]
        alt user == null
            UM-->>LF: throws AuthenticationException("Username does not exist.")
            LF-->>U: Shows red error label
        else user found
            UM->>PU: hash(password) [SHA-256 -> 64-char hex]
            alt !user.getPasswordHash().equals(hash)
                UM-->>LF: throws AuthenticationException("Incorrect password.")
                LF-->>U: Shows red error label
            else hash matches
                UM-->>LF: returns User (Commuter / Driver / Owner)
                LF->>Sys: signIn(user)
                Sys->>TM: new TripManager(username, storage).load()
                Sys->>TM: new ExpenseManager(username, storage).load()
                LF->>MF: new MainFrame(user).setVisible(true)
                Note right of MF: Builds sidebar & CardLayout panels\nONLY for user.getAllowedModules()
                LF->>MF: offerTour() -> AppTour.offer()
                Note right of AT: Opens Welcome tour card ONLY if\n!JeepSyncSystem.hasFinishedTour(user)
                LF->>LF: dispose()
            end
        end
    else Continue as Guest
        U->>LF: Clicks "Continue as Guest"
        LF->>LF: new Guest() [username="Guest", temporary fee=1000.00]
        LF->>Sys: signIn(guest)
        Note right of Sys: guest.isGuest() == true:\ncreates temporary TripManager() & ExpenseManager()\nwith storage == null (never touches DB)
        LF->>MF: new MainFrame(guest).setVisible(true)
        LF->>MF: offerTour() [opens in every new guest session]
        LF->>LF: dispose()
    end
```

---

## 2. Create Account + Live Email Validation + Supabase 6-Digit OTP Flow

```mermaid
flowchart TD
    A["User fills Create Account form in LoginFrame"] --> B["Live typing checks:\n1. PasswordRulesBox.follow() -> PasswordUtil.checkRules()\n2. 600ms Timer -> EmailCheck.of(email, users)\n   - Damerau-Levenshtein typo check (e.g. gmial.com -> gmail.com)\n   - Duplicate email check\n   - Gmail 6-30 char & dot rules"]
    B --> C["User clicks 'Create Account' -> LoginFrame.register()"]
    C --> D["UserManager.checkNewAccount() validates:\n- Last & First Name non-empty; Middle Initial 0-2 letters\n- Valid email regex & not taken & no typo/Gmail error\n- Username ^[A-Za-z0-9_]{3,20}$, not 'Guest', not taken\n- Password passes all 5 rules & matches Confirm Password\n- Role in {Commuter, Driver, Owner}"]
    D -->|"InvalidInputException"| E["Red error message shown on form; nothing saved"]
    D -->|"All checks pass"| F{"EmailCode.isSetUp()?\n(PROJECT_URL & PUBLISHABLE_KEY non-empty)"}
    F -->|"No (empty constants)"| K["LoginFrame.createAccount()"]
    F -->|"Yes (configured in EmailCode.java)"| G["Switch to codeBox (EmailCodeBox.start)"]
    G --> H["Daemon Thread calls EmailCode.send(email):\nPOST /auth/v1/otp -> starts 60s resend countdown Timer"]
    H --> I["User types 6-digit code (DigitsOnly DocumentFilter)\nand clicks 'Verify & Create Account'"]
    I --> J["Daemon Thread calls EmailCode.check(email, code):\nPOST /auth/v1/verify"]
    J -->|"Answer.WRONG / TRIES / OFFLINE"| I2["Shows red problem message; user retries or resends"]
    J -->|"Answer.RIGHT"| K
    K --> L["UserManager.register():\n1. Hashes password with PasswordUtil.hash() (SHA-256)\n2. Instantiates Commuter / Driver / Owner\n3. Adds to users ArrayList & usersByUsername HashMap\n4. Calls storage.insert(Table.USERS, null, account)\n   (rolls back memory via forget(account) if DB insert fails)"]
    L --> M["Redirects to Sign In box with username pre-filled\n(AppTour does NOT open until first actual Sign In)"]
```

---

## Key Points to Highlight in Defense

- **Two-Stage Validation Before Any Database Write:** `checkNewAccount()` validates every field *before* sending an email OTP, and **re-runs** inside `UserManager.register()` *after* OTP confirmation (`UserManager.java:167`) in case state changed while waiting.
- **UI Responsiveness During Network Calls:** `EmailCodeBox.inBackground()` (`EmailCodeBox.java:320-346`) spawns a named daemon thread (`"JeepSync email code"`) for `HttpURLConnection` calls and marshals UI updates back onto the EDT via `SwingUtilities.invokeLater(...)`, guarding stale responses with a generation counter (`myRun == run`).
