/* ==================================
   JEEPSYNC APP TOUR
   A step-by-step tour of the pages in the signed-in
   account's menu (commuter, driver, owner or guest):
   a dark overlay with a spotlight on each part, a
   pointer that moves to it, and a box that explains it.

   WHEN IT OPENS
   - By itself after a successful sign-in, if this account
     hasn't finished (or skipped) the tour yet. Sign In
     (login.html), Google / Facebook (js/google-signin.js)
     and Continue as Guest (welcome.html) put
     "jeepsync:tourStart" in sessionStorage just before
     they open the Dashboard. Creating an account never
     opens it (register.html goes to Sign In).
   - About -> "Start the tour again", any time.

   LOOKS THE SAME ON EVERY SCREEN (and as the desktop app's
   AppTour): the step box sits beside the part, its caret
   pointing at it. Only a part too tall for that gets the box
   along the bottom (or top) edge.

   SAVED
   - "jeepsync:<username>:tourDone" in localStorage once an
     account finishes or skips it. A guest's is kept in
     sessionStorage ("jeepsync:guest:tourDone"), so it is
     cleared on Logout and every new guest session gets
     the tour again.
   - "jeepsync:tourStep" in sessionStorage: the step the
     tour is on while the next page loads.

   Needs js/app.js (loaded first). Uses no outside files,
   so it works offline like the rest of the app.
================================== */

(function () {

"use strict";

/* only on the app pages (with the sidebar), for someone signed in */
if (typeof getRoleKey !== "function" ||
    !document.querySelector(".sidebar") ||
    !localStorage.getItem("username")) {
    return;
}

const START_KEY = "jeepsync:tourStart";
const STEP_KEY = "jeepsync:tourStep";

/* a tour left half-way for longer than this doesn't come back */
const STEP_KEEP_MS = 30 * 60 * 1000;

/* ==================================
   THE STEPS
   page:    the page the step is on (a key of APP_MENU_ITEMS)
   target:  what the spotlight goes around: CSS selectors,
            or functions that return elements
   phone:   a smaller target for narrow screens
   point:   where the pointer taps (default: the target)
   sidebar: the target is in the sidebar
   text:    a string, or a function of the account
================================== */

/* the page section (form-section) that holds this element */
const sectionOf = selector => () => {
    const el = document.querySelector(selector);
    return el ? el.closest(".form-section") : null;
};

/* the About page's LTFRB hotline box */
const hotlineSection = () => {
    const lead = document.querySelector(".about-lead");
    return lead ? lead.closest("section") : null;
};

/* the first element inside a section (nothing if there's no section) */
const inside = (getSection, selector) => () => {
    const section = getSection();
    return section ? section.querySelector(selector) : null;
};

const S = {

    menu: {
        page: "dashboard",
        sidebar: true,
        target: "#sidebarMenu",
        point: ".sidebar-menu a.active",
        title: "Your menu",
        text: a =>
            (a.guest
                ? "Every page you can try as a guest is listed here."
                : `Every page your ${a.role} account can open is listed here.`) +
            " The page you're on is shown in yellow." +
            (a.phone ? " On a phone, tap the menu button at the top to open this list." : "")
    },

    matrix: {
        page: "dashboard",
        target: [
            "#fareMatrixSection h2",
            "#routeSeg",
            "#fareMatrixSection .table-wrap tbody tr:nth-child(4)"
        ],
        phone: [
            "#fareMatrixSection h2",
            "#routeSeg",
            "#fareMatrixSection .table-wrap tbody tr:nth-child(2)"
        ],
        point: "#routeSeg",
        title: "Route Fare Matrix",
        text: "The official fares for every stop, from km 0 to km 17, for Regular and for " +
              "Senior/Student/PWD passengers. Use the direction switch to flip between " +
              "Lipa → Tanauan and Tanauan → Lipa."
    },

    fare: {
        page: "fare",
        target: ".main-content section.form-section",
        phone: [
            () => {
                const groups = document.querySelectorAll(".main-content .form-section .form-group");
                return groups[groups.length - 1];
            },
            ".calculate-btn"
        ],
        point: ".calculate-btn",
        title: "Fare Calculator",
        text: "Choose where the trip starts (From), where it ends (To) and the passenger type, " +
              "then tap Calculate Fare."
    },

    fareResult: {
        page: "fare",
        target: ".main-content .result-card",
        title: "Computed Fare",
        text: "The fare for the trip you chose, taken from the official fare matrix. Students, " +
              "senior citizens and PWDs pay the lower discounted fare."
    },

    tripSummary: {
        page: "trip",
        target: ".main-content .dashboard-cards",
        title: "Trip totals",
        text: "Total Passengers counts the trips you've recorded and Total Collection adds up " +
              "their fares. Both change as you record, edit or delete trips."
    },

    recordTrip: {
        page: "trip",
        target: sectionOf("#recordBtn"),
        phone: [".fare-preview", "#recordBtn"],
        point: "#recordBtn",
        title: "Record a passenger trip",
        text: "Pick the passenger's current location, destination and passenger type. " +
              "The fare fills in by itself; tap Record Trip to save it."
    },

    tripRecords: {
        page: "trip",
        target: [
            inside(sectionOf("#tripTable"), "h2"),
            inside(sectionOf("#tripTable"), ".filter-row"),
            "#tripTable thead",
            "#tripTable tbody tr:nth-child(-n+2)"
        ],
        phone: [
            inside(sectionOf("#tripTable"), "h2"),
            inside(sectionOf("#tripTable"), ".filter-row")
        ],
        point: "#search",
        title: "Your trip records",
        text: "Every trip you've recorded. Search by place, filter by passenger type or " +
              "change the order. Edit fixes a mistake; Delete removes a trip."
    },

    clearTrips: {
        page: "trip",
        target: () => {
            const button = document.getElementById("clearBtn");
            return button ? button.closest(".table-footer") : null;
        },
        point: "#clearBtn",
        title: "Clear all trips",
        text: "The count shows how many trips are listed. Clear all trips deletes every trip " +
              "and resets the totals. It asks you first, because it can't be undone."
    },

    expenseSummary: {
        page: "expense",
        target: ".main-content .dashboard-cards",
        title: "Expense totals",
        text: "Total Expenses adds up every expense you've entered, with today's amount under " +
              "it. Total Transactions counts the entries."
    },

    expenses: {
        page: "expense",
        target: () => {
            const button = document.getElementById("addExpenseBtn");
            return button ? button.closest(".section-header") : null;
        },
        point: "#addExpenseBtn",
        title: "Add your expenses",
        text: "Tap + Add Expense for fuel, maintenance and other costs: the date, what it was " +
              "for, how you paid and the amount. Export CSV saves the list as a spreadsheet file."
    },

    expenseRecords: {
        page: "expense",
        target: [
            inside(sectionOf("#expenseTable"), ".filter-row"),
            "#expenseTable thead",
            "#expenseTable tbody tr:nth-child(-n+2)"
        ],
        phone: [inside(sectionOf("#expenseTable"), ".filter-row")],
        point: "#searchExpense",
        title: "Your expense records",
        text: "Every expense you've entered. Search by description or reference number, or " +
              "change the order. Edit fixes an entry; Delete removes it."
    },

    reportCards: {
        page: "report",
        target: ".main-content .dashboard-cards",
        phone: [
            ".main-content .dashboard-cards .dashboard-card:nth-child(5)",
            ".main-content .dashboard-cards .dashboard-card:nth-child(6)"
        ],
        title: "Today's report",
        text: a => a.guest
            ? "The day at a glance from the trips and expenses you try: passengers, collection, " +
              "expenses, the boundary fee and the driver's income. Settlement Status shows " +
              "whether the boundary is covered."
            : "Your day at a glance: passengers, collection, expenses, the boundary fee and " +
              "your income. Settlement Status shows whether today's boundary is covered."
    },

    settlement: {
        page: "report",
        target: sectionOf(".settlement-list"),
        phone: [".settlement-list li.total", "#ownerPicker"],
        point: "#ownerSelect",
        title: "Boundary settlement",
        text: "Choose the owner you drive for. Your expenses and the owner's boundary fee " +
              "are taken from the collection; what's left is your income."
    },

    guestSettlement: {
        page: "report",
        target: sectionOf(".settlement-list"),
        phone: [".settlement-list li.total", ".boundary-setting"],
        point: "#boundaryFeeInput",
        title: "Try a boundary settlement",
        text: "Type any boundary fee and tap Update Boundary Fee. The expenses and the " +
              "boundary fee are taken from the collection; what's left is the driver's " +
              "income. It's cleared when you log out."
    },

    transfer: {
        page: "report",
        target: "#transferSection",
        phone: ["#transferTitle", "#transferSection .transfer-actions"],
        point: "#transferPrimaryBtn",
        title: "Send records to your owner",
        text: "Your records stay on this phone. Tap Save Records File and send it to your " +
              "owner. Use Open File for the owner file your owner sends you."
    },

    ownerCards: {
        page: "report",
        target: ".main-content .dashboard-cards",
        phone: [
            ".main-content .dashboard-cards .dashboard-card:nth-child(5)",
            ".main-content .dashboard-cards .dashboard-card:nth-child(6)"
        ],
        title: "All your jeepneys today",
        text: "Passengers, collection, expenses and boundary fees of every jeepney that " +
              "drives for you, added together. Settlement Status shows how many have " +
              "covered their boundary."
    },

    jeepneys: {
        page: "report",
        target: "#jeepneySection",
        phone: ["#jeepneySection h2", "#jeepneyTable tbody tr:first-child"],
        point: "#jeepneyTable .view-btn",
        title: "Reports by jeepney",
        text: "One row for each driver who chose you as their owner, with today's figures " +
              "and status. Tap View to see that driver's full report."
    },

    ownerFee: {
        page: "report",
        target: sectionOf(".settlement-list"),
        phone: [".boundary-setting", "#saveBoundaryBtn"],
        point: "#boundaryFeeInput",
        title: "Your boundary fee",
        text: "Set the fixed amount each driver pays you per day, then tap Update Boundary Fee."
    },

    ownerTransfer: {
        page: "report",
        target: "#transferSection",
        phone: ["#transferTitle", "#transferSection .transfer-actions"],
        point: "#transferPrimaryBtn",
        title: "Drivers on other phones",
        text: "Records stay on each phone. Open Driver File adds a driver's records to your " +
              "reports. Save Owner File makes the file your drivers need to choose you as " +
              "their owner."
    },

    typeTable: {
        page: "report",
        target: sectionOf("#typeTable"),
        phone: [inside(sectionOf("#typeTable"), "h2"), "#typeTable"],
        title: "Collection by passenger type",
        text: a =>
            (a.role === "owner"
                ? "Today's passengers of all your jeepneys by type: Regular, Student, Senior Citizen and PWD."
                : "Today's passengers by type: Regular, Student, Senior Citizen and PWD.") +
            " Collected is what each group paid; Discount Given is how much less than the " +
            "regular fare they paid."
    },

    receipt: {
        page: "report",
        target: ".main-content .receipt-launch",
        point: ".receipt-launch .receipt-btn",
        title: "Today's receipt",
        text: a => a.role === "driver"
            ? "View Receipt shows today's full breakdown, ready to download or print. At the " +
              "end of your shift, tap Save Today's Report there to keep it under Saved Reports."
            : a.role === "owner"
            ? "View Receipt shows today's full breakdown for all your jeepneys, ready to " +
              "download or print."
            : "View Receipt shows today's full breakdown from what you entered, ready to " +
              "download or print."
    },

    savedReports: {
        page: "report",
        target: sectionOf("#historyTable"),
        phone: [inside(sectionOf("#historyTable"), "h2"), "#historyHelp"],
        title: "Saved reports",
        text: a => a.guest
            ? "Drivers keep their saved daily reports here. Guests can't save reports: create " +
              "a driver account to keep yours."
            : a.role === "owner"
            ? "The daily reports your drivers saved. Tap View to open one, or Delete to remove " +
              "one you no longer need."
            : "The daily reports you've saved. Tap View to open one, or Delete to remove one " +
              "you no longer need."
    },

    /* Profile: only the password and delete boxes (registered accounts) */
    password: {
        page: "profile",
        target: "#passwordSection",
        phone: ["#passwordTitle", "#passwordNote", "#currentPasswordGroup", "#newPassword"],
        point: "#passwordForm button[type='submit']",
        title: a => a.hasPassword ? "Change your password" : "Set a password",
        text: a => a.hasPassword
            ? "Type your current password, then the new one twice. The Password Requirements " +
              "list shows which rules the new password meets."
            : "You signed up with Google or Facebook. Set a password here to also sign in with " +
              "your username and password, for example when you have no internet."
    },

    deleteAccount: {
        page: "profile",
        target: "#deleteSection",
        point: "#deleteForm .delete-btn",
        title: "Delete your account",
        text: a =>
            "Deletes your account for good; it can't be undone." +
            (a.role === "driver" ? " Your trips, expenses and saved reports go with it." :
             a.role === "owner" ? " Drivers who chose you will need to choose a new owner." : "") +
            (a.hasPassword ? " Type your password to confirm." : " Type your username to confirm.")
    },

    replay: {
        page: "about",
        target: "#tourSection",
        point: "#replayTourBtn",
        title: "See this tour again",
        text: "Forgot where something is? Tap Start the tour again here any time."
    },

    about: {
        page: "about",
        target: [
            inside(hotlineSection, "h2"),
            inside(hotlineSection, ".about-grid")
        ],
        phone: [
            inside(hotlineSection, "h2"),
            inside(hotlineSection, ".about-item")
        ],
        title: "About and the LTFRB hotline",
        text: a =>
            "Report overcharging, refusal to take passengers or reckless driving to the LTFRB " +
            "using these numbers." + (a.phone ? " Tap a number to call or text it." : "")
    },

    objectives: {
        page: "about",
        target: "#aboutObjectives",
        phone: ["#aboutObjectives h2", "#aboutObjectives .about-item"],
        title: "Who JeepSync is for",
        text: "Commuters get quick, accurate fares. Drivers record their collections and " +
              "expenses. Owners monitor boundary settlements, trips and reports."
    },

    features: {
        page: "about",
        target: "#aboutFeatures",
        phone: ["#aboutFeatures h2", "#aboutFeatures .about-item:nth-child(-n+2)"],
        title: "Core features",
        text: "What JeepSync does: the Fare Calculator, the driver and owner dashboards, and " +
              "the daily boundary settlement reports."
    },

    install: {
        page: "about",
        target: "#aboutInstall",
        point: "#aboutInstall .about-install-btn",
        title: "Download the app",
        text: "Install JeepSync on this phone or computer. It opens like a normal app and " +
              "works without internet."
    },

    account: {
        page: "about",
        sidebar: true,
        target: ".sidebar-footer",
        point: ".logout-btn",
        title: "Your account",
        text: a => a.guest
            ? "You're using JeepSync as a guest. Tap Logout when you're done: " +
              "everything you entered as a guest is removed."
            : "Your username and account type are shown here. Tap Logout when you're " +
              "done, especially on a shared phone."
    }
};

/* each role's tour follows the order of its menu, and each page
   from top to bottom (on About: the hotline, objectives, features,
   the App Tour box, Download the app, then the account box).
   A part this account doesn't have on screen is skipped. Guests have
   no steps on Profile. */
const PROFILE_STEPS = [S.password, S.deleteAccount];
const ABOUT_STEPS = [S.about, S.objectives, S.features, S.replay, S.install, S.account];

const ROLE_STEPS = {
    commuter: [S.menu, S.matrix, S.fare, S.fareResult,
               ...PROFILE_STEPS, ...ABOUT_STEPS],
    driver:   [S.menu, S.matrix, S.fare, S.fareResult,
               S.tripSummary, S.recordTrip, S.tripRecords, S.clearTrips,
               S.expenseSummary, S.expenses, S.expenseRecords,
               S.reportCards, S.settlement, S.typeTable, S.receipt, S.transfer, S.savedReports,
               ...PROFILE_STEPS, ...ABOUT_STEPS],
    owner:    [S.menu, S.matrix, S.fare, S.fareResult,
               S.ownerCards, S.jeepneys, S.ownerFee, S.typeTable, S.receipt,
               S.ownerTransfer, S.savedReports,
               ...PROFILE_STEPS, ...ABOUT_STEPS],
    guest:    [S.menu, S.matrix, S.fare, S.fareResult,
               S.tripSummary, S.recordTrip, S.tripRecords, S.clearTrips,
               S.expenseSummary, S.expenses, S.expenseRecords,
               S.reportCards, S.guestSettlement, S.typeTable, S.receipt, S.savedReports,
               ...ABOUT_STEPS]
};

/* ==================================
   HELPERS
================================== */

const role = getRoleKey();
const guest = role === "guest";
const steps = ROLE_STEPS[role] || ROLE_STEPS.guest;

const motion = !window.matchMedia("(prefers-reduced-motion: reduce)").matches;
const phoneQuery = window.matchMedia("(max-width: 900px)");
const isPhone = () => phoneQuery.matches;

const sleep = ms => new Promise(resolve => setTimeout(resolve, ms));
const wait = ms => sleep(motion ? ms : 0);
const clamp = (n, lo, hi) => Math.max(lo, Math.min(n, Math.max(lo, hi)));
const cap = s => s.charAt(0).toUpperCase() + s.slice(1);
const scroller = document.scrollingElement || document.documentElement;

const $ = id => document.getElementById(id);

/* the menu key of a page file, e.g. "trip-viewer.html" -> "trip" */
function pageKeyOf(file) {
    const name = String(file || "").replace(/\.html$/, "");
    return Object.keys(APP_MENU_ITEMS).find(key =>
        APP_MENU_ITEMS[key].href.replace(/\.html$/, "") === name) || null;
}

const here = pageKeyOf(getCurrentPage());

/* the tour only runs on the pages in this account's menu */
if (!here || !canAccessPage(APP_MENU_ITEMS[here].href)) {
    return;
}

/* the first name, for the Welcome and Finished boxes */
function firstName() {
    const name = String(getDisplayName() || "").trim();
    return name.split(/\s+/)[0] || name;
}

/* how the step texts talk about this account */
function about() {
    const current = $("currentPasswordGroup");
    return {
        role,
        guest,
        phone: isPhone(),
        /* Google / Facebook accounts may have no password yet (Profile) */
        hasPassword: !current || !current.hidden
    };
}

function isDone() {
    try {
        return getDataStorage().getItem(getDataKey("tourDone")) === "1";
    } catch (error) {
        return false;
    }
}

function markDone() {
    try {
        getDataStorage().setItem(getDataKey("tourDone"), "1");
    } catch (error) {
        /* storage full or blocked: the tour may open again next time */
    }
}

/* the step the tour is on, kept while the next page loads */
function saveStep(i, dir) {
    try {
        sessionStorage.setItem(STEP_KEY, JSON.stringify({
            user: localStorage.getItem("username"),
            step: i,
            dir,
            time: Date.now()
        }));
    } catch (error) {
        /* without sessionStorage the tour stops at the next page */
    }
}

function readStep() {
    try {
        const saved = JSON.parse(sessionStorage.getItem(STEP_KEY));
        if (saved &&
            saved.user === localStorage.getItem("username") &&
            Number.isInteger(saved.step) &&
            Date.now() - saved.time < STEP_KEEP_MS) {
            return saved;
        }
    } catch (error) {
        /* nothing usable saved */
    }
    return null;
}

function clearStep() {
    try {
        sessionStorage.removeItem(STEP_KEY);
    } catch (error) {
        /* nothing to clear */
    }
}

/* the step to show on this page when the saved one is on another page
   (e.g. after the browser's Back button): the last one here at or before
   it, else the first one here after it */
function stepOnThisPage(i) {
    i = clamp(i, 0, steps.length - 1);
    for (let j = i; j >= 0; j--) {
        if (steps[j].page === here) return j;
    }
    for (let j = i + 1; j < steps.length; j++) {
        if (steps[j].page === here) return j;
    }
    return -1;
}

/* ==================================
   THE TOUR'S OWN ELEMENTS
================================== */

const tour = document.createElement("div");

tour.className = "tour";
tour.id = "tour";
tour.hidden = true;

tour.innerHTML = `
    <div class="tour-blocker" id="tourBlocker"></div>
    <div class="tour-dim"></div>
    <div class="tour-spot" id="tourSpot"></div>

    <div class="tour-pointer" id="tourPointer" aria-hidden="true">
        <span class="tour-ripple"></span>
        <svg viewBox="0 0 32 32">
            <path d="M5 3 L5 25.5 L11 20 L15.2 29 L19.4 27.1 L15.3 18.4 L23.5 18.4 Z"
                  fill="#ffffff" stroke="#0038A8" stroke-width="2" stroke-linejoin="round"/>
        </svg>
    </div>

    <div class="tour-tip" id="tourTip" role="dialog" aria-modal="true"
         aria-labelledby="tourTitle" aria-describedby="tourText">

        <span class="tour-caret" id="tourCaret"></span>

        <div class="tour-tip-top">
            <span class="tour-count" id="tourCount"></span>
            <span class="tour-role" id="tourRole"></span>
        </div>

        <div class="tour-progress" id="tourProgress" role="progressbar"
             aria-label="Tour progress" aria-valuemin="0">
            <span id="tourBar"></span>
        </div>

        <h2 id="tourTitle"></h2>
        <p id="tourText"></p>

        <div class="tour-actions">
            <button type="button" class="tour-skip" id="tourSkip">Skip tour</button>
            <div class="tour-nav">
                <button type="button" class="tour-prev" id="tourPrev">Previous</button>
                <button type="button" class="tour-next" id="tourNext">Next</button>
            </div>
        </div>

    </div>

    <div class="tour-card" id="tourWelcome" role="dialog" aria-modal="true"
         aria-labelledby="tourWelcomeTitle" aria-describedby="tourWelcomeText" hidden>
        <img class="tour-card-icon" src="icons/icon-192.png" alt="" width="72" height="72">
        <span class="tour-eyebrow">Getting started</span>
        <h2 id="tourWelcomeTitle"></h2>
        <p id="tourWelcomeText"></p>
        <ul class="tour-pages" id="tourWelcomePages"></ul>
        <p class="tour-meta" id="tourWelcomeMeta"></p>
        <div class="tour-card-actions">
            <button type="button" class="tour-prev" id="tourWelcomeSkip">Skip for now</button>
            <button type="button" class="tour-next" id="tourWelcomeStart">Start tour</button>
        </div>
    </div>

    <div class="tour-card" id="tourDone" role="dialog" aria-modal="true"
         aria-labelledby="tourDoneTitle" aria-describedby="tourDoneText" hidden>
        <div class="tour-check" id="tourDoneIcon">
            <svg viewBox="0 0 24 24" aria-hidden="true"><path d="M5 12.5l4.5 4.5L19 7.5"/></svg>
        </div>
        <span class="tour-eyebrow">Tour complete</span>
        <h2 id="tourDoneTitle"></h2>
        <p id="tourDoneText"></p>
        <div class="tour-card-actions">
            <button type="button" class="tour-prev" id="tourRestart">Restart tour</button>
            <button type="button" class="tour-next" id="tourHome">Go to Dashboard</button>
        </div>
    </div>

    <div class="tour-confetti" id="tourConfetti"></div>

    <p class="tour-sr" id="tourLive" aria-live="polite"></p>
`;

document.body.appendChild(tour);

const spot = $("tourSpot");
const pointer = $("tourPointer");
const tip = $("tourTip");
const welcome = $("tourWelcome");
const done = $("tourDone");
const confetti = $("tourConfetti");

const state = {
    active: false,
    step: -1,
    run: 0,          /* bumped to cancel a step that is still animating */
    tweening: false, /* the tour is scrolling the page */
    asking: false,   /* the Skip question is open */
    leaving: false   /* going to the next page */
};

/* ==================================
   PAGE, MENU, OPEN AND CLOSE
================================== */

/* the parts of the page that can't be used while the tour is open */
function setPageInert(on) {
    document.querySelectorAll(".sidebar, .main-content, .mobile-topbar, .install-bar")
        .forEach(el => { el.inert = on; });
}

const sidebarEl = document.querySelector(".sidebar");

const menuIsOpen = () => sidebarEl.classList.contains("open");

/* the phone menu (same as the menu button in js/app.js) */
function setMenuOpen(open) {
    const button = document.querySelector(".mobile-topbar .menu-btn");
    sidebarEl.classList.toggle("open", open);
    document.body.classList.toggle("menu-open", open);
    if (button) {
        button.setAttribute("aria-expanded", String(open));
        button.setAttribute("aria-label", open ? "Close menu" : "Open menu");
    }
}

/* the phone menu slides in or out (.3s, css in style.css): wait until it
   has stopped, so the spotlight is measured where the menu ends up and
   not half-way. A busy phone can start the slide late, so a fixed wait
   isn't enough */
function menuMoved() {
    void getComputedStyle(sidebarEl).transform;   /* starts the slide now */
    const slides = typeof sidebarEl.getAnimations === "function"
        ? sidebarEl.getAnimations().map(a => a.finished.catch(() => {}))
        : [wait(330)];
    const frame = () => new Promise(resolve => {
        requestAnimationFrame(() => resolve());
        setTimeout(resolve, 60);   /* no frames in a hidden tab */
    });
    return Promise.race([Promise.all(slides), sleep(1000)]).then(frame);
}

/* the menu stopped moving while a step in it is shown: measure it again */
sidebarEl.addEventListener("transitionend", event => {
    if (event.target === sidebarEl && event.propertyName === "transform" &&
        state.active && !state.tweening && tip.classList.contains("visible")) {
        layoutStep(true);
    }
});

function openTour() {
    state.active = true;
    tour.hidden = false;
    document.body.classList.add("tour-on");
    setPageInert(true);
}

function closeTour() {
    state.run++;
    state.active = false;
    state.step = -1;
    tour.hidden = true;
    document.body.classList.remove("tour-on");
    tour.classList.remove("show-spot", "show-card", "no-anim");
    tip.classList.remove("visible");
    hideCards();
    confetti.innerHTML = "";
    setPageInert(false);
}

function hideCards() {
    [welcome, done].forEach(card => {
        card.hidden = true;
        card.classList.remove("visible");
    });
}

function showCard(card, focusId) {
    tour.classList.remove("show-spot");
    tour.classList.add("show-card");
    tip.classList.remove("visible");
    [welcome, done].forEach(c => {
        if (c !== card) {
            c.hidden = true;
            c.classList.remove("visible");
        }
    });
    card.hidden = false;
    void card.offsetWidth;   /* lay it out first so it fades in */
    card.classList.add("visible");
    $(focusId).focus({ preventScroll: true });
    return Promise.resolve();
}

/* the box after a first sign-in */
function showWelcome() {
    openTour();
    $("tourWelcomeTitle").textContent =
        guest ? "Welcome to JeepSync!" : `Welcome to JeepSync, ${firstName()}!`;
    $("tourWelcomeText").textContent = guest
        ? "Here's a quick look at the pages you can try as a guest. It takes a few minutes."
        : `Here's a quick look at the pages in your ${role} account. It takes a few minutes.`;
    $("tourWelcomePages").innerHTML = "";
    getMenuForRole().forEach(item => {
        const li = document.createElement("li");
        li.textContent = item.label;
        $("tourWelcomePages").appendChild(li);
    });
    $("tourWelcomeMeta").textContent = `${steps.length} steps · You can skip at any time`;
    $("tourLive").textContent = "";
    showCard(welcome, "tourWelcomeStart");
}

/* the box after the last step */
function finish() {
    state.run++;
    markDone();
    clearStep();
    if (isPhone()) setMenuOpen(false);
    $("tourDoneTitle").textContent =
        guest ? "You're all set!" : `You're all set, ${firstName()}!`;
    $("tourDoneText").textContent = (guest
        ? "You've seen every page you can try as a guest."
        : `You've seen every page in your ${role} account.`) +
        " To see this tour again, open About and tap Start the tour again.";
    $("tourLive").textContent = "Tour complete.";
    showCard(done, "tourHome").then(burst);
}

/* a small burst in the JeepSync colours, synced to the checkmark settle */
function burst() {
    if (!motion) return;
    setTimeout(() => {
        if (!state.active || done.hidden) return;
        confetti.innerHTML = "";
        const icon = $("tourDoneIcon").getBoundingClientRect();
        const x = icon.left + icon.width / 2;
        const y = icon.top + icon.height / 2;
        const colors = ["#0038A8", "#FCD116", "#CE1126", "#FFFDF8"];
        for (let i = 0; i < 38; i++) {
            const bit = document.createElement("i");
            const angle = (Math.PI * 2 * i) / 38 + (Math.random() - .5) * .35;
            const spread = 85 + Math.random() * 145;
            const ux = Math.cos(angle) * spread;
            const uy = Math.sin(angle) * spread * .85 - 70;
            bit.style.left = x + "px";
            bit.style.top = y + "px";
            bit.style.background = colors[i % colors.length];
            bit.style.setProperty("--ux", ux.toFixed(1) + "px");
            bit.style.setProperty("--uy", uy.toFixed(1) + "px");
            bit.style.setProperty("--fx", (ux * 1.28).toFixed(1) + "px");
            bit.style.setProperty("--fy", (uy + 230 + Math.random() * 160).toFixed(1) + "px");
            bit.style.setProperty("--r", (Math.random() * 540 - 270).toFixed(0) + "deg");
            bit.style.setProperty("--t", (1.1 + Math.random() * .55).toFixed(2) + "s");
            bit.style.setProperty("--delay", (Math.random() * .09).toFixed(2) + "s");
            confetti.appendChild(bit);
        }
        setTimeout(() => { confetti.innerHTML = ""; }, 2000);
    }, 180);
}

/* ==================================
   MEASURING AND PLACING
   Everything is in window pixels: the tour
   covers the whole window.
================================== */

/* the screen's width: a page wider than a small phone makes the tour
   (and the window) wider too, but the step box must stay on screen */
const viewW = () => Math.min(tour.clientWidth || Infinity, document.documentElement.clientWidth);
const viewH = () => tour.clientHeight || window.innerHeight;
const isNarrow = () => viewW() < 600;

/* shown on screen (not hidden, not in a closed menu). The phone menu
   counts as shown as soon as it opens: its slide-in may not have
   started yet, and until it does the browser still reports it hidden */
function isShown(el) {
    if (!el || el.getClientRects().length === 0) return false;
    if (menuIsOpen() && sidebarEl.contains(el)) return true;
    return getComputedStyle(el).visibility !== "hidden";
}

function findAll(item) {
    if (typeof item === "function") {
        return [].concat(item() || []);
    }
    return Array.from(document.querySelectorAll(item));
}

function targetsOf(step) {
    const list = (isNarrow() && step.phone) || step.target;
    const els = [];
    [].concat(list).forEach(item =>
        findAll(item).forEach(el => {
            if (isShown(el) && !els.includes(el)) els.push(el);
        })
    );
    return els;
}

/* the page may still be filling in: wait a little for the step's parts */
async function waitForTargets(step, run) {
    for (let tries = 0; tries < 15; tries++) {
        const els = targetsOf(step);
        if (els.length || run !== state.run) return els;
        await sleep(100);
    }
    return [];
}

function pointElOf(step, els) {
    const point = step.point && findAll(step.point).find(isShown);
    return point || els[0];
}

/* highest the step box may go: under the phone top bar, unless the menu is open */
function tipMinTop() {
    return (isPhone() && !menuIsOpen()) ? 72 : 12;
}

/* lowest the bottom of a box from "left" to "left + w" may go: near the
   window's edge, or above the "Powered by Netlify" badge. Netlify adds
   that badge to the live site by itself (bottom right, above everything,
   even the tour), so the step box's buttons must stay clear of it */
function floorFor(left, w) {
    const floor = viewH() - 12;
    const badge = document.getElementById("nl-badge-frame");
    if (!badge) return floor;
    const b = badge.getBoundingClientRect();
    if (!b.width || !b.height || b.top >= viewH() ||
        b.right <= left || b.left >= left + w) return floor;
    return Math.min(floor, b.top - 6);
}

/* a phone screen only, when the step box can't go beside the part
   (the part is taller than the space): the box goes along the bottom
   edge, or the top edge for a part low in the open menu, and the
   spotlight stays out from under it */
function dockFor(step, els) {
    if (!step.sidebar) return "bottom";
    const rects = els.map(el => el.getBoundingClientRect());
    const mid = (Math.min(...rects.map(r => r.top)) + Math.max(...rects.map(r => r.bottom))) / 2;
    return mid > viewH() / 2 ? "top" : "bottom";
}

/* the band of the window the spotlight may use (never under a docked
   step box: as far from it as from a box placed beside the part) */
function spotBounds(dock, th, inSidebar) {
    const H = viewH();
    const bounds = { top: (!inSidebar && isPhone()) ? 64 : 6, bottom: H - 6 };
    if (dock === "bottom") bounds.bottom = floorFor(12, tipWidth()) - th - 18;
    if (dock === "top") bounds.top = tipMinTop() + th + 18;
    return bounds;
}

/* where the targets will be after scrolling the page by "delta" */
function spotRect(els, delta, bounds) {
    const rects = els.map(el => el.getBoundingClientRect());
    const pad = 8;
    const W = viewW(), H = viewH();
    const b = bounds || { top: 6, bottom: H - 6 };
    let top = Math.min(...rects.map(r => r.top)) - delta - pad;
    let bottom = Math.max(...rects.map(r => r.bottom)) - delta + pad;
    const left = Math.max(Math.min(...rects.map(r => r.left)) - pad, 6);
    const right = Math.min(Math.max(...rects.map(r => r.right)) + pad, W - 6);
    top = Math.max(top, b.top);
    bottom = Math.max(Math.min(bottom, b.bottom), top + 24);
    return { top, left, width: right - left, height: bottom - top };
}

function pointFor(step, els, delta, r) {
    const b = pointElOf(step, els).getBoundingClientRect();
    const x = b.left + Math.min(b.width / 2, 56);
    const y = b.top - delta + Math.min(b.height / 2, 26);
    return {
        x: clamp(x, r.left + 6, r.left + r.width - 10),
        y: clamp(y, r.top + 6, r.top + r.height - 10)
    };
}

function moveSpot(r, radius = 18) {
    spot.style.top = r.top + "px";
    spot.style.left = r.left + "px";
    spot.style.width = r.width + "px";
    spot.style.height = r.height + "px";
    spot.style.borderRadius = radius + "px";
}

function movePointer(p) {
    pointer.style.transform = `translate(${p.x - 5}px, ${p.y - 3}px)`;
}

function tapPointer() {
    pointer.classList.remove("tap");
    void pointer.offsetWidth;
    pointer.classList.add("tap");
}

/* the step box: 360px wide (as in the desktop app), less on a small phone */
const TIP_WIDTH = 360;
const TIP_MIN_WIDTH = 280;

function tipWidth() {
    return Math.min(TIP_WIDTH, viewW() - 24);
}

/* the step box's height at this width */
function tipHeight(w) {
    tip.style.width = w + "px";
    return tip.offsetHeight;
}

/* where the step box goes beside the spotlight, tried in the same order
   as the desktop app (AppTour.placeTip): under it, over it, right of it,
   left of it (right first for a part in the menu). Nothing if none fits.
   "dock": straight along the bottom or top edge instead */
function planTip(r, p, inSidebar, dock) {
    const W = viewW(), m = 12, gap = 18;
    const minTop = tipMinTop();
    const tw = tipWidth();
    const th = tipHeight(tw);

    /* docked on a phone: the spotlight stops right above (or under) the
       box, so its caret still points at the part */
    if (dock) {
        return { side: dock, tw, th, left: m,
                 top: dock === "bottom" ? floorFor(m, tw) - th : minTop };
    }

    const order = inSidebar
        ? ["right", "bottom", "top", "left"]
        : ["bottom", "top", "right", "left"];
    for (const side of order) {
        if (side === "bottom" || side === "top") {
            const left = clamp(p.x - 44, m, W - tw - m);
            if (side === "bottom" && r.top + r.height + gap + th <= floorFor(left, tw)) {
                return { side, tw, th, left, top: r.top + r.height + gap };
            }
            if (side === "top" && r.top - gap - th >= minTop) {
                return { side, tw, th, left, top: r.top - gap - th };
            }
        } else {
            /* beside the spotlight the box may be a little narrower (down to 280px) */
            const room = side === "right" ? W - m - (r.left + r.width + gap) : r.left - gap - m;
            const w = Math.min(TIP_WIDTH, room);
            if (w >= TIP_MIN_WIDTH) {
                const h = tipHeight(w);
                const left = side === "right" ? r.left + r.width + gap : r.left - gap - w;
                return { side, tw: w, th: h, left, top: clamp(p.y - 44, minTop, floorFor(left, w) - h) };
            }
        }
    }
    return null;
}

/* beside the spotlight, its caret pointing at the part; when nothing
   fits, in a corner (as in the desktop app) */
function placeTip(r, p, inSidebar, dock) {
    let pos = planTip(r, p, inSidebar, dock);
    if (!pos) {
        const W = viewW(), H = viewH();
        const tw = tipWidth(), th = tipHeight(tw);
        const left = isNarrow() ? 12 : W - tw - 20;
        const lower = r.top + r.height / 2 > H / 2;
        pos = { side: "dock", tw, th, left, top: lower ? tipMinTop() : floorFor(left, tw) - th };
    }

    tip.style.width = pos.tw + "px";
    tip.dataset.side = pos.side;
    tip.style.top = pos.top + "px";
    tip.style.left = pos.left + "px";

    const caret = $("tourCaret");
    if (pos.side === "bottom" || pos.side === "top") {
        caret.style.left = clamp(p.x - pos.left - 8, 20, pos.tw - 36) + "px";
        caret.style.top = "";
    } else if (pos.side === "right" || pos.side === "left") {
        caret.style.top = clamp(p.y - pos.top - 8, 20, pos.th - 36) + "px";
        caret.style.left = pos.side === "left" ? "auto" : "";
    }
}

/* where everything goes for a step: how far the page scrolls (if
   "scroll"), the spotlight, the pointer, and on a phone screen
   whether the step box has to dock (dockFor) */
function layoutFor(step, els, scroll) {
    const inSidebar = !!step.sidebar;
    const th = tipHeight(tipWidth());
    const ptEl = pointElOf(step, els);
    const at = dock => {
        const delta = (scroll && !inSidebar) ? scrollDelta(els, th, dock, ptEl) : 0;
        const r = spotRect(els, delta, spotBounds(dock, th, inSidebar));
        return { delta, r, p: pointFor(step, els, delta, r), dock };
    };
    const beside = at(null);
    if (!isNarrow() || planTip(beside.r, beside.p, inSidebar, null)) return beside;
    return at(dockFor(step, els));
}

/* how far to scroll the page so the target (and the step box) are in view */
function scrollDelta(els, tipH, dock, ptEl) {
    const rects = els.map(el => el.getBoundingClientRect());
    const top = Math.min(...rects.map(r => r.top));
    const h = Math.max(...rects.map(r => r.bottom)) - top;
    const floor = floorFor(0, viewW());
    const minTop = isPhone() ? 80 : 24;
    const room = (dock ? floor - tipH - 26 : floor - 12) - minTop;
    let want;
    if (dock) {
        /* centred in the space above the step box; if it's too tall,
           its top goes first, but the part the pointer taps stays in view */
        want = h <= room ? minTop + (room - h) / 2 : minTop;
        const tapBottom = ptEl.getBoundingClientRect().bottom - top + 16;
        if (h > room && tapBottom > room) want = minTop - (tapBottom - room);
    } else {
        const pair = h + 26 + tipH;
        want = pair <= room ? minTop + (room - pair) / 2
             : h <= room ? minTop + (room - h) / 2
             : minTop;
    }
    const max = scroller.scrollHeight - scroller.clientHeight;
    return Math.round(clamp(top - want, -scroller.scrollTop, max - scroller.scrollTop));
}

function scrollPage(delta, ms) {
    return new Promise(resolve => {
        const start = scroller.scrollTop;
        if (Math.abs(delta) < 2 || !motion) {
            scroller.scrollTop = start + delta;
            resolve();
            return;
        }
        state.tweening = true;
        const t0 = performance.now();
        let ended = false;
        const end = () => {
            if (ended) return;
            ended = true;
            scroller.scrollTop = start + delta;
            state.tweening = false;
            resolve();
        };
        const tick = now => {
            if (ended) return;
            const p = Math.min(1, (now - t0) / ms);
            const e = p < .5 ? 4 * p * p * p : 1 - Math.pow(-2 * p + 2, 3) / 2;
            scroller.scrollTop = start + delta * e;
            if (p < 1) requestAnimationFrame(tick);
            else end();
        };
        requestAnimationFrame(tick);
        /* in case the browser skips frames (e.g. a hidden tab) */
        setTimeout(end, ms + 200);
    });
}

function fillTip(step, i) {
    const n = steps.length;
    $("tourCount").textContent = `Step ${i + 1} of ${n}`;
    $("tourRole").textContent = `${cap(role)} tour`;
    $("tourBar").style.width = ((i + 1) / n * 100) + "%";
    $("tourProgress").setAttribute("aria-valuemax", String(n));
    $("tourProgress").setAttribute("aria-valuenow", String(i + 1));
    const words = about();
    const title = typeof step.title === "function" ? step.title(words) : step.title;
    $("tourTitle").textContent = title;
    $("tourText").textContent = typeof step.text === "function" ? step.text(words) : step.text;
    $("tourPrev").disabled = i === 0;
    $("tourNext").textContent = i === n - 1 ? "Finish" : "Next";
    $("tourLive").textContent = `Step ${i + 1} of ${n}: ${title}`;
}

/* ==================================
   GOING TO A STEP
================================== */

/* from the Welcome box, Restart, or About -> Start the tour again */
function startTour(i) {
    openTour();
    hideCards();
    tour.classList.remove("show-card");
    /* the spotlight and pointer start in the middle */
    tour.classList.add("no-anim");
    const W = viewW(), H = viewH();
    moveSpot({ top: H / 2 - 30, left: W / 2 - 30, width: 60, height: 60 }, 30);
    movePointer({ x: W / 2, y: H / 2 });
    void tour.offsetWidth;
    tour.classList.remove("no-anim");
    goTo(i, 1);
}

/* a page just opened in the middle of the tour: the spotlight starts on
   this page's menu link (computer) or its name in the top bar (phone),
   where it was when the previous page tapped it */
function resumeTour(i, dir) {
    openTour();
    hideCards();
    tour.classList.add("no-anim", "show-spot");
    const from = isPhone()
        ? document.querySelector(".mobile-topbar .mobile-page")
        : document.querySelector(".sidebar-menu a.active");
    if (isShown(from) && from.offsetWidth > 0) {
        const r = spotRect([from], 0);
        moveSpot(r, 22);
        movePointer(pointFor({}, [from], 0, r));
    } else {
        const W = viewW(), H = viewH();
        moveSpot({ top: H / 2 - 30, left: W / 2 - 30, width: 60, height: 60 }, 30);
        movePointer({ x: W / 2, y: H / 2 });
    }
    void tour.offsetWidth;
    tour.classList.remove("no-anim");
    goTo(i, dir);
}

/* to a step on another page: the pointer taps that page in the menu,
   then the page opens and the tour goes on there */
async function hopTo(key, i, dir, run) {
    const item = APP_MENU_ITEMS[key];
    if (isPhone() && !menuIsOpen()) {
        setMenuOpen(true);
        await menuMoved();
        if (run !== state.run) return;
    }
    const link = sidebarEl.querySelector(`.sidebar-menu a[href="${item.href}"]`);
    $("tourLive").textContent = `Opening ${item.label}`;
    if (isShown(link)) {
        const r = spotRect([link], 0);
        moveSpot(r, 22);
        movePointer(pointFor({}, [link], 0, r));
        await wait(440);
        if (run !== state.run) return;
        tapPointer();
        await wait(190);
    }
    /* the Skip question is open: wait for the answer */
    while (state.asking && run === state.run) {
        await sleep(100);
    }
    if (run !== state.run) return;
    state.leaving = true;
    saveStep(i, dir);
    window.location.href = item.href;
}

async function goTo(i, dir) {
    if (i < 0 || i >= steps.length || state.leaving) return;
    const run = ++state.run;
    const step = steps[i];
    dir = dir || (i >= state.step ? 1 : -1);
    state.step = i;
    saveStep(i, dir);

    tip.classList.remove("visible");
    tour.classList.remove("show-card");
    tour.classList.add("show-spot");
    hideCards();

    if (step.page !== here) {
        hopTo(step.page, i, dir, run);
        return;
    }

    const inSidebar = !!step.sidebar;

    if (isPhone() && inSidebar !== menuIsOpen()) {
        setMenuOpen(inSidebar);
        await menuMoved();
        if (run !== state.run) return;
    }

    const els = await waitForTargets(step, run);
    if (run !== state.run) return;

    /* this part isn't on the page (e.g. hidden for this account):
       go on to the next step in the same direction */
    if (!els.length) {
        if (i + dir >= steps.length) finish();
        else if (i + dir < 0) goTo(i + 1, 1);
        else goTo(i + dir, dir);
        return;
    }

    fillTip(step, i);
    const { delta, r, p } = layoutFor(step, els, true);

    moveSpot(r);
    movePointer(p);
    await Promise.all([scrollPage(delta, 380), wait(400)]);
    if (run !== state.run) return;

    tapPointer();
    layoutStep(false);
    tip.classList.add("visible");
    $("tourNext").focus({ preventScroll: true });
}

/* put the spotlight, pointer and step box back on the current step */
function layoutStep(animate) {
    const step = steps[state.step];
    if (!state.active || !step || step.page !== here || !tour.classList.contains("show-spot")) return;
    const els = targetsOf(step);
    if (!els.length) return;
    if (!animate) tour.classList.add("no-anim");
    const { r, p, dock } = layoutFor(step, els, false);
    moveSpot(r);
    movePointer(p);
    placeTip(r, p, !!step.sidebar, dock);
    if (!animate) {
        void tour.offsetWidth;
        tour.classList.remove("no-anim");
    }
}

const tipShowing = () => state.active && !state.tweening && tip.classList.contains("visible");

/* the mouse wheel still scrolls the page under the tour */
$("tourBlocker").addEventListener("wheel", event => {
    event.preventDefault();
    window.scrollBy(0, event.deltaMode === 1 ? event.deltaY * 16 : event.deltaY);
}, { passive: false });

window.addEventListener("scroll", () => {
    if (tipShowing()) layoutStep(false);
}, { passive: true });

/* pictures and fonts that load late can move the page a little */
window.addEventListener("load", () => {
    if (tipShowing()) layoutStep(true);
});

/* a new width (turning the phone, resizing the window) measures the step
   again; a phone's address bar showing or hiding only moves things */
let lastWidth = window.innerWidth;
let resizeTimer = null;

window.addEventListener("resize", () => {
    clearTimeout(resizeTimer);
    resizeTimer = setTimeout(() => {
        if (!state.active || state.leaving) return;
        const widthChanged = window.innerWidth !== lastWidth;
        lastWidth = window.innerWidth;
        if (!isPhone() && menuIsOpen()) setMenuOpen(false);
        if (state.step >= 0 && tour.classList.contains("show-spot") && steps[state.step].page === here) {
            if (widthChanged) goTo(state.step, 1);
            else if (tipShowing()) layoutStep(false);
        }
    }, 150);
});

/* ==================================
   BUTTONS, SKIP, KEYBOARD
================================== */

$("tourNext").addEventListener("click", () =>
    state.step >= steps.length - 1 ? finish() : goTo(state.step + 1, 1)
);

$("tourPrev").addEventListener("click", () => goTo(state.step - 1, -1));

$("tourSkip").addEventListener("click", askSkip);
$("tourWelcomeSkip").addEventListener("click", askSkip);
$("tourWelcomeStart").addEventListener("click", () => startTour(0));
$("tourRestart").addEventListener("click", () => startTour(0));

$("tourHome").addEventListener("click", () => {
    closeTour();
    clearStep();
    if (isPhone()) setMenuOpen(false);
    if (here === "dashboard") {
        window.scrollTo(0, 0);
    } else {
        window.location.href = APP_MENU_ITEMS.dashboard.href;
    }
});

/* "Skip the tour?" in the app's own Yes/No dialog (js/app.js) */
async function askSkip() {
    if (state.asking) return;
    state.asking = true;
    const yes = await confirmDialog({
        title: "Skip the tour?",
        message: "You can start it again any time from the About page.",
        confirmLabel: "Skip tour"
    });
    state.asking = false;
    if (!yes || !state.active) return;
    markDone();
    clearStep();
    closeTour();
    if (isPhone()) setMenuOpen(false);
    showToast("Tour skipped. You can start it again from the About page.", "info");
}

function trapTab(event, box) {
    const buttons = Array.from(box.querySelectorAll("button"))
        .filter(b => !b.disabled && b.offsetParent !== null);
    if (!buttons.length) return;
    const i = buttons.indexOf(document.activeElement);
    event.preventDefault();
    buttons[event.shiftKey ? (i <= 0 ? buttons.length - 1 : i - 1) : (i + 1) % buttons.length].focus();
}

/* on window, before the page's own shortcuts (e.g. Esc closing the phone menu);
   the app's Yes/No dialog handles its own keys first and marks them handled */
window.addEventListener("keydown", event => {
    if (!state.active || event.defaultPrevented ||
        document.querySelector(".app-dialog-overlay:not(.app-modal):not([hidden])")) {
        return;
    }
    const box = !welcome.hidden ? welcome : !done.hidden ? done : tip;
    if (event.key === "Escape") {
        event.preventDefault();
        event.stopPropagation();
        if (!done.hidden) {
            closeTour();
            if (isPhone()) setMenuOpen(false);
        } else {
            askSkip();
        }
    } else if (event.key === "Tab") {
        event.stopPropagation();
        trapTab(event, box);
    } else if (box === tip && tip.classList.contains("visible") &&
               (event.key === "ArrowRight" || event.key === "ArrowLeft")) {
        event.preventDefault();
        event.stopPropagation();
        if (event.key === "ArrowRight") $("tourNext").click();
        else if (!$("tourPrev").disabled) $("tourPrev").click();
    }
}, true);

/* ==================================
   ABOUT: "Start the tour again"
================================== */

function setupReplay() {
    const button = $("replayTourBtn");
    if (!button || button.dataset.ready) return;
    button.dataset.ready = "1";
    const text = $("tourSectionText");
    if (text) {
        text.textContent = guest
            ? "A step-by-step look at the pages you can try as a guest. It takes a few minutes."
            : `A step-by-step look at the pages in your ${role} account. It takes a few minutes.`;
    }
    button.addEventListener("click", () => {
        state.leaving = false;
        startTour(0);
    });
}

/* ==================================
   START
================================== */

function boot() {
    setupReplay();

    /* just signed in: the Welcome box, unless this account already
       finished (or skipped) the tour */
    if (here === "dashboard" && sessionStorage.getItem(START_KEY) === "1") {
        sessionStorage.removeItem(START_KEY);
        clearStep();
        if (!isDone()) showWelcome();
        return;
    }

    /* in the middle of the tour: go on with the step for this page */
    const saved = readStep();
    if (!saved) {
        clearStep();
        return;
    }
    const i = steps[saved.step] && steps[saved.step].page === here
        ? saved.step
        : stepOnThisPage(saved.step);
    if (i < 0) {
        clearStep();
        return;
    }
    resumeTour(i, saved.dir === -1 ? -1 : 1);
}

/* Back / Forward can show a page kept in memory without running it again */
window.addEventListener("pageshow", event => {
    if (!event.persisted) return;
    closeTour();
    if (isPhone()) setMenuOpen(false);
    state.leaving = false;
    if (localStorage.getItem("username")) boot();
});

boot();

})();
