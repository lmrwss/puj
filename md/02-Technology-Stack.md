# 02 — Technology Stack (Part B)

> [!IMPORTANT]
> **Rule Applied:** Every technology listed below was verified against actual `import` statements, `.class` bytecode headers, `run.bat`, `.vscode/settings.json`, and `lib/` JAR manifests—nothing is assumed.

---

## 1. Complete Verified Technology Inventory

| Technology | Version / Artifact | Status | Exact Source Evidence | Role in JeepSync |
|---|---|---|---|---|
| **Java SE (JDK)** | Source requires **JDK 11+**; `bin/Main.class` compiled with **JDK 21** (class major version `65`) | `CONFIRMED` | [run.bat](file:///d:/puj/PUJ%20-%20Copy/run.bat#L4-L29), `bin/jeepsync/Main.class` (`0xCAFEBABE`, major `65`) | Core language, OOP runtime, collections, `java.time`, crypto, networking, I/O |
| **Java Swing & AWT** | `javax.swing.*`, `java.awt.*` (JDK standard library) | `CONFIRMED` | All 22 classes in [jeepsync.ui](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/ui) + [Main.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/Main.java#L3-L4) | Desktop GUI windows, panels, layouts, tables, dialogs, custom 2D graphics (`Avatar`, `AppTour`) |
| **JDBC API** | `java.sql.*` (JDK standard library) | `CONFIRMED` | [DatabaseStore.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/data/DatabaseStore.java#L4-L10) | Standard Java API (`DriverManager`, `Connection`, `Statement`, `PreparedStatement`, `ResultSet`) to run SQL |
| **SQLite + Xerial JDBC Driver** | `lib/sqlite-jdbc-3.54.1.0.jar` (`org.xerial:sqlite-jdbc` v`3.54.1.0`, driver class `org.sqlite.JDBC`) | `CONFIRMED` | [DatabaseStore.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/data/DatabaseStore.java#L36-L68), `lib/sqlite-jdbc-3.54.1.0.jar` | Embedded single-file relational database (`data/jeepsync.db`) storing all 5 persistent tables |
| **Java I/O (UTF-8 File Streams)** | `java.io.*`, `java.nio.charset.StandardCharsets` | `CONFIRMED` | [TextFileStore.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/data/TextFileStore.java#L3-L12), [Theme.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/ui/Theme.java#L18-L23) | Fallback pipe-delimited (`|`) `.txt` storage, `.csv` expense export, `.txt` report export, `ImageIO` logo loading |
| **HTTPS / REST Client (`HttpURLConnection`)** | `java.net.HttpURLConnection`, `java.net.URL` + **Supabase Auth OTP API** | `CONFIRMED` | [EmailCode.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/service/EmailCode.java#L7-L10) (`lines 36–37, 309–363`) | Sends (`POST /auth/v1/otp`) and verifies (`POST /auth/v1/verify`) 6-digit email verification codes |
| **Java Cryptography (`MessageDigest`)** | `java.security.MessageDigest` (`"SHA-256"`) | `CONFIRMED` | [PasswordUtil.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/util/PasswordUtil.java#L4-L5) (`lines 57–78`) | One-way SHA-256 hashing of user passwords into 64-char hex strings |
| **Java Date/Time API** | `java.time.LocalDate`, `LocalDateTime`, `DateTimeFormatter` | `CONFIRMED` | `User`, `TripRecord`, `Expense`, `DailyReport`, `SavedReport`, `FinishedTour`, `Format` | Timezone-clean ISO-8601 dates (`2026-11-18`) and human-readable formatting (`November 18, 2026`) |
| **Build & Packaging** | `run.bat` (`javac` $\rightarrow$ `bin/`, `java -cp "bin;lib\*"`) + `.vscode/settings.json` | `CONFIRMED` | [run.bat](file:///d:/puj/PUJ%20-%20Copy/run.bat#L25-L29), [settings.json](file:///d:/puj/PUJ%20-%20Copy/.vscode/settings.json) | Zero-Maven/Gradle compilation and classpath execution for Windows & VS Code |

> [!NOTE]
> **Only ONE external `.jar` library is used in the entire project!**
> Aside from `lib/sqlite-jdbc-3.54.1.0.jar`, **100% of JeepSync**—including its UI, graphics animations, SHA-256 hashing, CSV generation, JSON escaping/parsing in `EmailCode`, and HTTPS calls—is built using **pure standard JDK libraries**!

---

## 2. Deep-Dive Explanations for Each Technology

### A. Java Version (`CONFIRMED`)
- **Simple explanation:** Java is the programming language and virtual machine (JVM) that compiles `.java` source files into `.class` bytecode that runs on any computer with a JDK/JRE.
- **Technical detail in JeepSync:**
  - `run.bat` (lines `4, 34`) specifies **JDK 11 or newer**, and `sqlite-jdbc-3.54.1.0.jar`'s `MANIFEST.MF` is a Multi-Release JAR (`Java-Version: 8`, `Build-Jdk-Spec: 11`).
  - Inspecting the compiled header of `bin/jeepsync/Main.class` reveals magic bytes `0xCAFEBABE` and **major version `65`**, proving the precompiled `bin/` folder was compiled with **Java 21 (JDK 21 LTS)**.
  - Interestingly, the source code itself strictly uses **Java 8–compatible language syntax** (lambdas `->`, method references `User::getFullName`, `java.time`, `try-with-resources`; it intentionally uses `HttpURLConnection` instead of Java 11's `HttpClient`—see comment in [EmailCode.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/service/EmailCode.java#L25-L26)—and avoids `var`, `record`, or pattern-matching `switch`), giving maximum compatibility across campus lab PCs running JDK 11, 17, or 21!

### B. Java Swing & AWT (`CONFIRMED`)
- **Simple explanation:** Java Swing is Java's built-in toolkit for desktop windows, buttons, dropdowns, tables, and pop-up dialogs.
- **Why JeepSync uses it:** Fulfils BatStateU OOP 101 Section E (*"Java Swing-based for the final application"*), runs natively offline without a browser, and requires zero external UI frameworks.
- **Where it appears:** Exclusively inside `jeepsync.ui` (`JFrame`, `JPanel`, `JDialog`, `JTable`, `JScrollPane`, `CardLayout`, `GridBagLayout`, `BorderLayout`, `GridLayout`, `FlowLayout`, `Timer`, `DocumentFilter`, and `Graphics2D` custom painting in `Avatar` and `AppTour`) plus startup dialogs in `Main.java`.

### C. SQLite & JDBC (`org.sqlite.JDBC`) (`CONFIRMED`)
- **Simple explanation:**
  - **SQLite** is a relational SQL database stored inside **one regular file** (`data/jeepsync.db`) instead of requiring a separate background server like MySQL/XAMPP.
  - **JDBC (Java Database Connectivity)** is the "translator bridge" built into Java (`java.sql.*`) that lets Java code send SQL commands (`CREATE TABLE`, `INSERT`, `SELECT`, `UPDATE`, `DELETE`) to a database driver (`sqlite-jdbc-3.54.1.0.jar`).
- **Why JeepSync uses it:** During a classroom defense or when submitting the project folder on another PC, a MySQL server might not be installed or configured with the same port/password. With SQLite + `lib/sqlite-jdbc-3.54.1.0.jar`, double-clicking `run.bat` creates and opens `data/jeepsync.db` automatically with **zero database installation**.
- **Where it appears:** `DatabaseStore.java` (`DRIVER_CLASS = "org.sqlite.JDBC"`, URL `"jdbc:sqlite:" + file.getPath()`) and SQL builder `Table.java`.

### D. Pipe-Delimited UTF-8 Text Files (`TextFileStore`) (`CONFIRMED`)
- **Simple explanation:** A backup storage system that saves each record as one line of text separated by vertical bars (`|`), like `Driver|juan|Juan Dela Cruz|...`, inside `data/*.txt`.
- **Why JeepSync uses it:**
  1. Satisfies OOP 101 Section C (*"File reading and writing"*).
  2. Acts as an **automatic fallback** if `sqlite-jdbc-3.54.1.0.jar` is missing (`JeepSyncSystem.chooseStorage()`).
  3. Migrates older text files into SQLite on first database creation (`DatabaseStore.importFrom()`).
  4. Writes exported `.csv` expense spreadsheets and `.txt` daily reports (`TextFileStore.writeTextFile()`).

### E. `HttpURLConnection` & Supabase Auth OTP (`CONFIRMED`)
- **Simple explanation:** When a user registers or changes their email, JeepSync sends a tiny HTTPS JSON request over the internet to a Supabase Auth endpoint, which emails a 6-digit one-time code (OTP) to prove the email address is real.
- **Why `HttpURLConnection` instead of an SDK?** Zero third-party Maven dependencies are needed, and [EmailCode.java](file:///d:/puj/PUJ%20-%20Copy/src/jeepsync/service/EmailCode.java#L25-L27) explicitly notes that `HttpURLConnection` avoids Windows socket initialization issues occasionally seen with `java.net.http.HttpClient`. **Crucial fact:** Supabase *only* sends and checks the 6-digit code; **all user accounts and passwords stay locally in `data/jeepsync.db`**.

---

## 3. Code Walkthrough — How `run.bat` Packages & Launches the App

Look at lines `25` and `29` of [run.bat](file:///d:/puj/PUJ%20-%20Copy/run.bat#L25-L29):

```bat
"%JAVAC%" -encoding UTF-8 -d bin -sourcepath src src\jeepsync\Main.java
"%JAVA%" -cp "bin;lib\*" jeepsync.Main
```

1. `-encoding UTF-8`: Ensures Unicode characters in source comments/strings compile identically on any Windows locale.
2. `-d bin -sourcepath src src\jeepsync\Main.java`: Tells `javac` to start at `Main.java`, automatically follow imports across all 59 `.java` files in `src/`, and output compiled `.class` package folders into `bin/`.
3. `-cp "bin;lib\*" jeepsync.Main`: Launches the JVM with **both** `bin` (your compiled classes) and every `.jar` inside `lib\` (`sqlite-jdbc-3.54.1.0.jar`) on the classpath, starting `jeepsync.Main.main(String[] args)`.

---

## 4. Defense Relevance & Knowledge Check

### Why the Panel Asks About This
Panelists routinely ask: *"Why SQLite instead of MySQL?"*, *"What is JDBC?"*, and *"What external libraries did you download vs. write yourself?"*

### Knowledge Check
1. What is the difference between **SQLite**, **JDBC (`java.sql.*`)**, and **`sqlite-jdbc-3.54.1.0.jar`**? Which one is the database, which is Java's standard interface, and which is the driver?
2. What happens if you accidentally delete `lib/sqlite-jdbc-3.54.1.0.jar` right before running `run.bat`? Does JeepSync crash?
3. Does JeepSync store user accounts or jeepney trips in Supabase? What is Supabase used for?
