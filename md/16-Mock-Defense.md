# 16 — Interactive Mock Defense Training Guide

This guide prepares you for live **1-on-1 Mock Defense Practice** with me whenever you say **"Start Mock Defense"** in chat.

---

## 1. How Our Live Mock Defense Works (Strict Panel Rules)

When you tell me you are ready to begin mock defense practice, I will switch into **BatStateU OOP 101 Panelist Mode** following these exact rules:

1. **One Question at a Time:** I will ask **only ONE question** and stop—waiting for you to type your answer in your own words, just like standing in front of Ms. Hernandez, Ms. Kayo, Engr. Pernia, Engr. Garcia, or Mr. Bucad.
2. **No Hints Before You Try:** I will **never** reveal the model answer before your attempt.
3. **Honest 10-Point Evaluation After Every Answer:**
   - **Score (`X / 10`)** across Correctness (3), Technical & Source Accuracy (3), OOP/Architecture Connection (2), and Clarity/Confidence (2).
   - **What You Got Right** (specific praise for accurate points).
   - **What Was Missing or Inaccurate** (catching vague wording or misconceptions before the real panel does).
   - **Upgraded Panel-Ready Answer** (natural 3–5 sentence phrasing anchored to actual JeepSync classes/methods).
   - **Follow-Up Question or Next Progressive Round** (gradually climbing from Level 1 Warm-Up $\rightarrow$ Level 2 OOP & Code Tracing $\rightarrow$ Level 3 Database/Security $\rightarrow$ Level 4 Challenging Curveballs).

---

## 2. The 4-Step "C-E-W-L" Formula for Answering Any Panel Question

Whenever a panelist asks you a technical question, structure your spoken answer in **15–30 seconds** using **C-E-W-L**:

1. **C — Concept / Direct Answer (1 sentence):** Answer *Yes/No* or define the concept plainly right away.
2. **E — Exact JeepSync Class & Method (1 sentence):** Name the actual `.java` file and method (`"In JeepSync, this is implemented in RecordManager.java inside addRecord()..."`).
3. **W — Walkthrough of How It Works (1–2 sentences):** State what the code actually does step-by-step.
4. **L — Why / Limitation (optional 1 sentence):** State *why* you designed it that way (or acknowledge a trade-off honestly if asked about security/scalability).

### Quick Comparison: Weak vs. Strong Student Answer
- **Weak (5/10 — vague textbook answer):**
  > *"Polymorphism means many forms. We used it in our user roles so different users have different menus."*
- **Strong (10/10 — C-E-W-L answer):**
  > *"Polymorphism lets one parent reference execute different overridden methods at runtime depending on the actual object type. In JeepSync, our abstract `User` class declares `getAllowedModules()`, and `Commuter`, `Driver`, `Owner`, and `Guest` each override it with their own module list. That lets `MainFrame` loop over `user.getAllowedModules()` to build the sidebar and `CardLayout` pages without writing `if-else` checks for every role."*

---

## 3. How to Handle Unexpected / Curveball Questions Calmly

1. **If asked about a feature JeepSync does NOT have** (e.g., *"Does JeepSync track live GPS location or support multiple routes?"*):
   - Never bluff! Say clearly: *"For our OOP 101 scope, JeepSync focuses specifically on the official 18-stop Tanauan–Lipa route stored in `RouteData.java` using index-based kilometer distances rather than live GPS. Making routes configurable in a database table would be a natural future expansion."*
2. **If asked to open a specific file in VS Code during Q&A:**
   - Use [17-Code-Reference-Index.md](./17-Code-Reference-Index.md) to memorize which package each class lives in (`model`, `service`, `data`, `ui`, `exception`, `util`) so you can open any file in under 3 seconds!
3. **If you blank on a method name:**
   - Describe the **package, class responsibility, and data structure** accurately—panelists reward genuine understanding over memorizing every line number.

---

## 4. Ready to Start? Choose Your Practice Mode in Chat!

Whenever you finish reviewing the study guides, reply in chat with any of these:
- **"Start Mock Defense"** — Full progressive simulation starting at Round 1 (Basic) up to Round 10 (Curveballs).
- **"Start Mock Defense — OOP Focus"** — Intensive drill on the **25-point Application of OOP Principles** rubric (`Encapsulation`, `Inheritance`, `Polymorphism`, `Abstraction`, `Generics`, `Collections`).
- **"Start Mock Defense — Hard / Level 4 Only"** — Tough code-inspection and architectural weakness questions right away.
