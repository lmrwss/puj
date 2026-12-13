# C4 Level 1 — System Context Diagram (`JeepSync Desktop`)

> [!NOTE]
> **What is a C4 System Context Diagram?**
> Imagine zooming all the way out on Google Maps so you only see the building (`JeepSync Desktop`), the people who walk in and out of it (the four user roles), and any outside service the building phones over the internet (`Supabase Auth OTP`). You do **not** see classes or database tables yet—only the big picture.

```mermaid
flowchart TB
    commuter["Commuter (Passenger)\nChecks official Tanauan-Lipa fare matrix\nand calculates trip fares"]
    driver["Driver (PUJ Operator)\nRecords passenger trips and expenses,\nlinks to an Owner, saves daily reports"]
    owner["Owner (Jeepney Operator)\nSets daily boundary fee and monitors\ndriver collections and settlements"]
    guest["Guest (Trial User)\nExplores all 7 modules in memory;\ndata resets on logout"]

    subgraph boundary["System Boundary — Local Desktop Computer"]
        jeepsync["JeepSync Desktop Application\nJava Swing GUI Application\n(Tanauan-Lipa PUJ Fare & Boundary Platform)"]
    end

    supabase(["Supabase Auth REST Service\nExternal HTTPS Service\n(kqlvjcxuxaygjfagerbi.supabase.co)"])

    commuter -->|"Views fare matrix & computes fares\n[Java Swing UI]"| jeepsync
    driver -->|"Logs trips/expenses & submits daily report\n[Java Swing UI]"| jeepsync
    owner -->|"Sets boundary fee & audits jeepney reports\n[Java Swing UI]"| jeepsync
    guest -->|"Tries all modules temporarily\n[Java Swing UI]"| jeepsync

    jeepsync -.->|"Sends & verifies 6-digit email OTP codes\non Sign-Up and Email Change\n[HTTPS JSON / HttpURLConnection]"| supabase
```

---

## Beginner Walkthrough (How to Explain This to the Panel)

1. **Four Actors (People) Use One Desktop System** (`CONFIRMED` — `User.java`, `Commuter.java`, `Driver.java`, `Owner.java`, `Guest.java`):
   - **Commuter:** Uses JeepSync as an official fare reference (`Dashboard` fare matrix and `Fare Calculator`) so they know exact regular and discounted LTFRB fares between stops on the Tanauan–Lipa route.
   - **Driver:** Uses all 7 modules to record passenger trips, track operational expenses (fuel, maintenance), link to their jeepney owner, and compute/save their daily boundary settlement report.
   - **Owner:** Sets the fixed daily **boundary fee** (default `₱1,000.00`) and monitors live and saved reports across every driver who selected them (each linked driver represents one jeepney).
   - **Guest:** Clicks *"Continue as Guest"* on `LoginFrame` to test every module without creating an account; all guest trips, expenses, and boundary fee edits live only in RAM and vanish upon logout (`JeepSyncSystem.signOut()`).
2. **Local-First Operation with One Optional Cloud Call** (`CONFIRMED` — `DatabaseStore.java`, `EmailCode.java:36-37`):
   - All accounts, trips, expenses, saved reports, and tour completion flags stay **locally on the computer** (never uploaded to Supabase).
   - The **only** external network call (`dashed arrow`) happens when creating a new account or changing an email address: `EmailCode` calls Supabase Auth (`/auth/v1/otp` and `/auth/v1/verify`) over HTTPS to send and verify a 6-digit verification code so the system confirms the email address is real and owned by the user.
