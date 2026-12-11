/* ==================================
   JEEPSYNC SHARED APP.JS
================================== */

/* ==================================
   USER FUNCTIONS
================================== */

function getUsername() {

    return localStorage.getItem(
        "username"
    ) || "Guest";
}

/* The signed-in account's role, e.g. driver or owner */
function getRole() {

    return localStorage.getItem(
        "role"
    ) || "Guest";
}

/* Signs the account out and goes back to the Welcome page */
function logoutUser() {

    /* a guest's temporary records are gone for good */
    if (isGuestUser()) {
        clearGuestData();
    }

    localStorage.removeItem(
        "username"
    );

    localStorage.removeItem(
        "fullname"
    );

    localStorage.removeItem(
        "role"
    );

    /* back to the Welcome page (Sign In, Create Account, Google,
       Facebook, Guest); "replace" so Back can't reopen this page */
    window.location.replace(
        "welcome.html"
    );
}

/* "Continue as Guest" saves username "Guest".
   Nobody logged in is treated as a guest too. */
function isGuestUser() {

    const role =
        (localStorage.getItem("role") || "").toLowerCase();

    return role === "" ||
           role === "guest" ||
           localStorage.getItem("username") === "Guest";
}

/* full name shown on the Profile page and in the sidebar avatar */
function getDisplayName() {

    if (isGuestUser()) {
        return "Guest User";
    }

    const username =
        localStorage.getItem("username");

    const users =
        JSON.parse(localStorage.getItem("users")) || [];

    const user =
        users.find(item => item.username === username);

    return (user && user.fullname) ||
           localStorage.getItem("fullname") ||
           getUsername();
}

/* "Juan Dela Cruz" -> "JC" */
function getInitials(name) {

    const parts =
        String(name || "").trim().split(/\s+/).filter(Boolean);

    if (parts.length === 0) {
        return "?";
    }

    return (parts[0][0] + (parts.length > 1 ? parts[parts.length - 1][0] : ""))
        .toUpperCase();
}

/* always one of: commuter, driver, owner, guest */
function getRoleKey() {

    if (isGuestUser()) {
        return "guest";
    }

    const role =
        localStorage.getItem("role").toLowerCase();

    return APP_ROLE_MENUS[role] ? role : "guest";
}

/* ==================================
   ROLE-BASED SIDEBAR + PAGE ACCESS
   One list for every page, so the
   sidebar and access always match.
================================== */

const APP_MENU_ITEMS = {
    dashboard: { label: "Dashboard",       href: "dashboard.html" },
    fare:      { label: "Fare Calculator", href: "fare-calculator.html" },
    trip:      { label: "Trip Viewer",     href: "trip-viewer.html" },
    expense:   { label: "Expense Viewer",  href: "expense-viewer.html" },
    report:    { label: "Report Viewer",   href: "report-viewer.html" },
    profile:   { label: "Profile",         href: "profile.html" },
    about:     { label: "About",           href: "about.html" }
};

/* every role ends with About */
const APP_ROLE_MENUS = {
    commuter: ["dashboard", "fare", "profile", "about"],
    driver:   ["dashboard", "fare", "trip", "expense", "report", "profile", "about"],
    owner:    ["dashboard", "fare", "report", "profile", "about"],
    guest:    ["dashboard", "fare", "trip", "expense", "report", "profile", "about"]
};

/* The file name of the page being shown, e.g. dashboard.html */
function getCurrentPage() {

    return decodeURIComponent(
        window.location.pathname.split("/").pop()
    ) || "dashboard.html";
}

/* menu items the current user is allowed to see */
function getMenuForRole(roleKey = getRoleKey()) {

    return APP_ROLE_MENUS[roleKey]
        .map(key => APP_MENU_ITEMS[key]);
}

/* True when this role may open the page */
function canAccessPage(page, roleKey = getRoleKey()) {

    return getMenuForRole(roleKey)
        .some(item => item.href === page);
}

/* pages that are not in the user's sidebar
   send them back to the dashboard */
function guardPageAccess() {

    /* nobody signed in (not even "Continue as Guest"), e.g. Back
       after Logout: go to the Welcome page instead */
    if (!localStorage.getItem("username")) {

        window.location.replace("welcome.html");

        return false;
    }

    const page = getCurrentPage();

    const isMenuPage =
        Object.values(APP_MENU_ITEMS)
            .some(item => item.href === page);

    if (isMenuPage && !canAccessPage(page)) {

        window.location.replace("dashboard.html");

        return false;
    }

    return true;
}

/* Sets up the sidebar links and menu for the signed-in account */
function setupSidebar() {

    const menu =
        document.querySelector(".sidebar .sidebar-menu");

    if (!menu) {
        return;
    }

    const page = getCurrentPage();

    menu.innerHTML =
        getMenuForRole().map(item => `
            <li>
                <a href="${item.href}"
                   ${item.href === page ? 'class="active"' : ""}>
                    <span class="label">${item.label}</span>
                </a>
            </li>
        `).join("");

    /* same initials as the Profile page avatar */
    const avatar =
        document.querySelector(".sidebar .sidebar-avatar");

    if (avatar) {

        const fullName = getDisplayName();

        avatar.textContent = getInitials(fullName);

        avatar.title = fullName;
    }

    const nameLabel =
        document.getElementById("displayUsername");

    const roleLabel =
        document.getElementById("displayRole");

    if (nameLabel) {
        nameLabel.textContent =
            isGuestUser() ? "Guest" : getUsername();
    }

    if (roleLabel) {
        roleLabel.textContent = getRoleKey();
    }
}
/* ==================================
   PER-ACCOUNT DATA
   Every account keeps its own trips and expenses:
     localStorage   "jeepsync:<username>:trips"
   Guests get a temporary copy that starts empty and is
   wiped on logout or a new guest session:
     sessionStorage "jeepsync:guest:trips"
   Owners read their drivers' data through the Report Viewer.
================================== */

const DATA_PREFIX = "jeepsync:";

const GUEST_DATA_PREFIX = DATA_PREFIX + "guest:";

/* The storage key of one account's list, e.g. its trips */
function getDataKey(name, accountUsername) {

    if (accountUsername) {
        return DATA_PREFIX + accountUsername + ":" + name;
    }

    return isGuestUser()
        ? GUEST_DATA_PREFIX + name
        : DATA_PREFIX + localStorage.getItem("username") + ":" + name;
}

/* Where an account's data is kept: sessionStorage for a guest, localStorage otherwise */
function getDataStorage(accountUsername) {

    return !accountUsername && isGuestUser()
        ? sessionStorage
        : localStorage;
}

/* the current account's list, or another account's
   (owner reading a connected driver) */
function readAccountData(name, accountUsername) {

    try {
        return JSON.parse(
            getDataStorage(accountUsername)
                .getItem(getDataKey(name, accountUsername))
        ) || [];
    } catch (error) {
        return [];
    }
}

/* Saves one of the signed-in account's lists (trips or expenses) */
function writeAccountData(name, value) {

    getDataStorage().setItem(
        getDataKey(name),
        JSON.stringify(value)
    );
}

/* everything a guest entered disappears */
function clearGuestData() {

    Object.keys(sessionStorage)
        .filter(key => key.startsWith(GUEST_DATA_PREFIX))
        .forEach(key => sessionStorage.removeItem(key));
}

/* ==================================
   RECORD IDS
   Every trip and expense gets its own id, so Edit and
   Delete still find the right record after sorting.
   Records saved before ids existed get one the first
   time their page opens (giveRecordsIds).
================================== */

function makeRecordId() {

    return Date.now().toString(36) +
        Math.random().toString(36).slice(2, 7);
}

/* Where the record with this id is in the list (-1 if missing) */
function findRecordIndex(list, id) {

    return list.findIndex(record => record.id === id);
}

/* adds missing ids; returns true when something changed */
function giveRecordsIds(list) {

    let changed = false;

    list.forEach(record => {

        if (!record.id) {
            record.id = makeRecordId();
            changed = true;
        }
    });

    return changed;
}

/* ==================================
   TRIP STORAGE
================================== */

function getTrips() {

    return readAccountData("trips");
}

/* The trips saved by the given account */
function getTripsOf(accountUsername) {

    return readAccountData("trips", accountUsername);
}

/* Saves the signed-in account's trips */
function saveTrips(trips) {

    writeAccountData("trips", trips);
}

/* Adds one trip to the signed-in account's records */
function addTrip(trip) {

    const trips =
        getTrips();

    trips.push({
        id: makeRecordId(),
        recordedAt: new Date().toISOString(),
        ...trip
    });

    saveTrips(trips);
}

/* changes a trip; it keeps its id and recorded time */
function updateTrip(id, changes) {

    const trips =
        getTrips();

    const index =
        findRecordIndex(trips, id);

    if (index < 0) {
        return false;
    }

    trips[index] = { ...trips[index], ...changes, id };

    saveTrips(trips);

    return true;
}

/* Removes the trip with this id */
function deleteTrip(id) {

    const trips =
        getTrips();

    const index =
        findRecordIndex(trips, id);

    if (index < 0) {
        return false;
    }

    trips.splice(index, 1);

    saveTrips(trips);

    return true;
}

/* ==================================
   EXPENSE STORAGE
================================== */

const PAYMENT_METHODS = ["Cash", "GCash", "Card"];

/* The signed-in account's expenses */
function getExpenses() {

    return readAccountData("expenses");
}

/* The expenses saved by the given account */
function getExpensesOf(accountUsername) {

    return readAccountData("expenses", accountUsername);
}

/* Saves the signed-in account's expenses */
function saveExpenses(expenses) {

    writeAccountData("expenses", expenses);
}

/* EXP-0001, EXP-0002, ... (one after the highest so far) */
function nextExpenseReference(expenses) {

    const highest =
        expenses.reduce((max, expense) => {

            const number =
                parseInt(String(expense.referenceNo || "").replace(/\D/g, ""), 10);

            return number > max ? number : max;
        }, 0);

    return "EXP-" + String(highest + 1).padStart(4, "0");
}

/* older expenses had no id or reference number,
   and some still carry the category they used to have */
function normalizeExpenses(expenses) {

    let changed =
        giveRecordsIds(expenses);

    expenses.forEach(expense => {

        if ("category" in expense) {
            delete expense.category;
            changed = true;
        }

        if (!expense.referenceNo) {
            expense.referenceNo = nextExpenseReference(expenses);
            changed = true;
        }
    });

    return changed;
}

/* Adds one expense to the signed-in account's records */
function addExpense(expense) {

    const expenses =
        getExpenses();

    expenses.push({
        id: makeRecordId(),
        referenceNo: nextExpenseReference(expenses),
        recordedAt: new Date().toISOString(),
        status: "Recorded",
        ...expense
    });

    saveExpenses(expenses);

    return expenses[expenses.length - 1];
}

/* changes an expense; it keeps its id, date and reference number */
function updateExpense(id, changes) {

    const expenses =
        getExpenses();

    const index =
        findRecordIndex(expenses, id);

    if (index < 0) {
        return false;
    }

    expenses[index] = { ...expenses[index], ...changes, id };

    saveExpenses(expenses);

    return true;
}

/* Removes the expense with this id */
function deleteExpense(id) {

    const expenses =
        getExpenses();

    const index =
        findRecordIndex(expenses, id);

    if (index < 0) {
        return false;
    }

    expenses.splice(index, 1);

    saveExpenses(expenses);

    return true;
}

/* ==================================
   FARE MATRIX
================================== */

const fareMatrix = {

    "Sabang": {
        regular: 14.00,
        discounted: 11.25
    },

    "City Hall": {
        regular: 14.00,
        discounted: 11.25
    },

    "Marawoy": {
        regular: 14.00,
        discounted: 11.25
    },

    "Balete Junction": {
        regular: 14.00,
        discounted: 11.25
    },

    "Inosluban School": {
        regular: 16.00,
        discounted: 12.75
    },

    "Inosluban PKI": {
        regular: 18.00,
        discounted: 14.50
    },

    "Bugtong": {
        regular: 20.00,
        discounted: 16.00
    },

    "San Andres": {
        regular: 22.00,
        discounted: 17.50
    },

    "Payapa Burol": {
        regular: 24.00,
        discounted: 19.25
    },

    "Payapa Labac": {
        regular: 26.00,
        discounted: 20.75
    },

    "Luta Sur": {
        regular: 28.00,
        discounted: 22.50
    },

    "Luta Norte": {
        regular: 30.00,
        discounted: 24.00
    },

    "Malvar Poblacion": {
        regular: 32.00,
        discounted: 25.50
    },

    "San Pioquinto": {
        regular: 34.00,
        discounted: 27.25
    },

    "Darasa Burol": {
        regular: 36.00,
        discounted: 28.75
    },

    "Darasa Labac": {
        regular: 38.00,
        discounted: 30.50
    },

    "Tanauan": {
        regular: 40.00,
        discounted: 32.00
    }
};

/* ==================================
   FARE CALCULATION
================================== */

function calculateFare(
    destination,
    passengerType
) {

    if (
        !fareMatrix[destination]
    ) {

        return 0;
    }

    if (
        passengerType === "Regular"
    ) {

        return fareMatrix[
            destination
        ].regular;
    }

    return fareMatrix[
        destination
    ].discounted;
}

/* ==================================
   FARE BY DISTANCE (origin -> destination)
   Stops in route order. A stop's position is its
   KM from Lipa City, so the fare for a trip is the
   fare matrix row for the KM between the two stops.
================================== */

const ROUTE_STOPS = [
    "Lipa City",
    ...Object.keys(fareMatrix)
];

/* the stops a passenger can ride between, for the From / To
   lists: in fare matrix order (Sabang first, Tanauan last),
   the same order as the route and the fare table */
const STOP_CHOICES =
    Object.keys(fareMatrix);

/* Kilometres between two stops, from the fare matrix */
function getTripDistance(origin, destination) {

    const from = ROUTE_STOPS.indexOf(origin);
    const to = ROUTE_STOPS.indexOf(destination);

    if (from === -1 || to === -1) {
        return 0;
    }

    return Math.abs(to - from);
}

/* returns { regular, fare } or null when the trip is not valid */
function calculateTripFare(
    origin,
    destination,
    passengerType
) {

    const km =
        getTripDistance(origin, destination);

    const row =
        fareMatrix[ROUTE_STOPS[km]];

    if (km === 0 || !row) {
        return null;
    }

    return {
        regular: row.regular,
        fare: passengerType === "Regular"
            ? row.regular
            : row.discounted
    };
}

/* ==================================
   COLLECTIONS
================================== */

function calculateCollection() {

    const trips =
        getTrips();

    let total = 0;

    trips.forEach(trip => {

        total += Number(
            trip.fare
        );
    });

    return total;
}

/* How many passengers (trips) the account has recorded */
function getPassengerCount() {

    return getTrips().length;
}

/* ==================================
   EXPENSES
================================== */

function calculateExpenses() {

    const expenses =
        getExpenses();

    let total = 0;

    expenses.forEach(expense => {

        total += Number(
            expense.amount
        );
    });

    return total;
}

/* ==================================
   DRIVER INCOME
================================== */

function calculateDriverIncome(
    boundaryFee
) {

    return calculateCollection()
         - calculateExpenses()
         - boundaryFee;
}

/* ==================================
   OWNER PROFIT
================================== */

function calculateOwnerProfit() {

    return calculateCollection()
         - calculateExpenses();
}

/* ==================================
   DAILY REPORT
================================== */

function generateDailyReport(
    boundaryFee = 1000
) {

    const report = {

        username:
            getUsername(),

        role:
            getRole(),

        passengers:
            getPassengerCount(),

        collection:
            calculateCollection(),

        expenses:
            calculateExpenses(),

        boundary:
            boundaryFee,

        income:
            calculateDriverIncome(
                boundaryFee
            ),

        profit:
            calculateOwnerProfit()
    };

    report.status =
        report.income >= 0
        ? "SETTLED"
        : "UNSETTLED";

    return report;
}

/* ==================================
   IN-PAGE CONFIRM DIALOG + TOAST
   Used instead of confirm() / alert(), which some
   browsers (like embedded app browsers) block.
================================== */

const appDialog = {
    element: null,
    resolve: null,
    lastFocus: null
};

/* Creates the in-page Yes/No dialog the first time it is needed */
function buildConfirmDialog() {

    const overlay = document.createElement("div");

    overlay.className = "app-dialog-overlay";
    overlay.hidden = true;

    overlay.innerHTML = `
        <div class="app-dialog"
             role="alertdialog"
             aria-modal="true"
             aria-labelledby="appDialogTitle"
             aria-describedby="appDialogMessage">

            <h2 id="appDialogTitle"></h2>

            <p id="appDialogMessage"></p>

            <div class="app-dialog-actions">

                <button type="button"
                        class="app-dialog-cancel"
                        data-answer="no">
                    Cancel
                </button>

                <button type="button"
                        class="app-dialog-confirm"
                        data-answer="yes">
                    Confirm
                </button>

            </div>

        </div>
    `;

    /* buttons answer; clicking the dark backdrop cancels */
    overlay.addEventListener("click", event => {

        const button = event.target.closest("[data-answer]");

        if (button) {
            closeConfirmDialog(button.dataset.answer === "yes");
        } else if (event.target === overlay) {
            closeConfirmDialog(false);
        }
    });

    document.body.appendChild(overlay);

    appDialog.element = overlay;

    return overlay;
}

/* Esc cancels, Tab stays inside the dialog.
   Capture on window so page shortcuts (like Esc closing
   the Report Viewer receipt) don't also fire. */
window.addEventListener("keydown", event => {

    const overlay = appDialog.element;

    if (!overlay || overlay.hidden) {
        return;
    }

    if (event.key === "Escape") {

        event.preventDefault();
        event.stopPropagation();

        closeConfirmDialog(false);

    } else if (event.key === "Tab") {

        const buttons = [...overlay.querySelectorAll("button")];

        const index = buttons.indexOf(document.activeElement);

        event.preventDefault();
        event.stopPropagation();

        const next = event.shiftKey
            ? (index <= 0 ? buttons.length - 1 : index - 1)
            : (index + 1) % buttons.length;

        buttons[next].focus();
    }
}, true);

/* confirmDialog({ title, message, confirmLabel, danger })
   resolves to true (confirmed) or false (cancelled) */
function confirmDialog(options) {

    const overlay =
        appDialog.element || buildConfirmDialog();

    /* a dialog that is still open counts as cancelled */
    if (appDialog.resolve) {
        closeConfirmDialog(false);
    }

    const confirmButton =
        overlay.querySelector(".app-dialog-confirm");

    overlay.querySelector("#appDialogTitle").textContent =
        options.title || "Are you sure?";

    overlay.querySelector("#appDialogMessage").textContent =
        options.message || "";

    confirmButton.textContent =
        options.confirmLabel || "Confirm";

    overlay.querySelector(".app-dialog")
        .classList.toggle("danger", !!options.danger);

    appDialog.lastFocus = document.activeElement;

    overlay.hidden = false;

    /* the safe choice has focus, so Enter can't delete by accident */
    overlay.querySelector(".app-dialog-cancel").focus();

    return new Promise(resolve => {
        appDialog.resolve = resolve;
    });
}

/* Closes the Yes/No dialog and gives back the answer */
function closeConfirmDialog(answer) {

    const resolve = appDialog.resolve;

    appDialog.resolve = null;

    if (appDialog.element) {
        appDialog.element.hidden = true;
    }

    if (appDialog.lastFocus && appDialog.lastFocus.focus) {
        appDialog.lastFocus.focus();
    }

    if (resolve) {
        resolve(answer);
    }
}

/* short message in the bottom-right corner.
   type: "success" (default), "error" or "info" */
function showToast(message, type = "success") {

    let toast =
        document.getElementById("appToast");

    if (!toast) {

        toast = document.createElement("div");

        toast.id = "appToast";
        toast.className = "app-toast";
        toast.setAttribute("role", "status");
        toast.setAttribute("aria-live", "polite");

        document.body.appendChild(toast);
    }

    toast.textContent = message;

    toast.className = "app-toast " + type + " show";

    clearTimeout(toast.hideTimer);

    toast.hideTimer = setTimeout(() => {
        toast.classList.remove("show");
    }, 4000);
}

/* ==================================
   PAGE MODALS (edit forms)
   <div class="app-dialog-overlay app-modal" id="tripModal" hidden>
       <form class="app-dialog app-form-dialog"> ... </form>
   </div>
   openModal(id) shows one and focuses its first field.
   Cancel ([data-close-modal]), Esc and the dark
   backdrop close it.
================================== */

let openModalId = null;

/* Shows the pop-up box with this id */
function openModal(id) {

    const overlay =
        document.getElementById(id);

    if (!overlay) {
        return;
    }

    overlay.hidden = false;

    openModalId = id;

    const first =
        overlay.querySelector("input:not([readonly]), select, textarea");

    if (first) {
        first.focus();
    }
}

/* Hides the pop-up box with this id */
function closeModal(id) {

    const overlay =
        document.getElementById(id || openModalId);

    if (overlay) {
        overlay.hidden = true;
    }

    openModalId = null;
}

document.addEventListener("click", event => {

    const modal =
        event.target.closest(".app-modal");

    if (!modal) {
        return;
    }

    if (event.target === modal ||
        event.target.closest("[data-close-modal]")) {

        closeModal(modal.id);
    }
});

/* the confirm dialog handles Esc first when it is open */
document.addEventListener("keydown", event => {

    if (event.key === "Escape" && openModalId) {
        closeModal(openModalId);
    }
});

/* ==================================
   RESET APP DATA
================================== */

async function clearSystemData() {

    const confirmed =
        await confirmDialog({
            title: "Clear all JeepSync records?",
            message: "This deletes every trip and expense record in your account. This cannot be undone.",
            confirmLabel: "Clear Records",
            danger: true
        });

    if (!confirmed) {
        return;
    }

    saveTrips([]);

    saveExpenses([]);

    location.reload();
}

/* ==================================
   START: every page with a sidebar
   gets the role-based menu + access check
================================== */

/* guests: say on the record pages that what they enter is temporary */
function showGuestNotice() {

    const pages = ["trip-viewer.html", "expense-viewer.html"];

    const container =
        document.querySelector(".main-content .page-container");

    if (!isGuestUser() || !pages.includes(getCurrentPage()) || !container) {
        return;
    }

    const notice = document.createElement("div");

    notice.className = "demo-banner";

    notice.innerHTML =
        "<span><strong>Guest view.</strong> Records you add here are temporary " +
        "and disappear when you log out. Create an account to keep them.</span>";

    container.prepend(notice);
}

/* ==================================
   PHONE MENU
   On narrow screens (style.css, max-width 900px) the
   sidebar slides in from the left. This adds the top
   bar with the menu button and the dark backdrop;
   the sidebar itself is the same as on a computer.
================================== */

function setupMobileMenu() {

    const sidebar =
        document.querySelector(".sidebar");

    if (!sidebar || document.querySelector(".mobile-topbar")) {
        return;
    }

    if (!sidebar.id) {
        sidebar.id = "sidebar";
    }

    const bar = document.createElement("header");

    bar.className = "mobile-topbar";

    bar.innerHTML = `
        <button type="button"
                class="menu-btn"
                aria-label="Open menu"
                aria-controls="${sidebar.id}"
                aria-expanded="false">
            <span></span><span></span><span></span>
        </button>
        <a class="mobile-brand" href="dashboard.html">
            <img src="icons/logo.png" alt="" width="30" height="30">
            JeepSync
        </a>
        <span class="mobile-page"></span>
    `;

    const current =
        getMenuForRole().find(item => item.href === getCurrentPage());

    bar.querySelector(".mobile-page").textContent =
        current ? current.label : "";

    const backdrop = document.createElement("div");

    backdrop.className = "sidebar-backdrop";

    document.body.prepend(bar);

    document.body.appendChild(backdrop);

    const button = bar.querySelector(".menu-btn");

    /* Opens or closes the sidebar menu on small screens */
    function setMenuOpen(open) {

        sidebar.classList.toggle("open", open);

        document.body.classList.toggle("menu-open", open);

        button.setAttribute("aria-expanded", String(open));

        button.setAttribute("aria-label", open ? "Close menu" : "Open menu");

        if (open) {

            const link = sidebar.querySelector(".sidebar-menu a");

            if (link) {
                link.focus();
            }
        }
    }

    button.addEventListener("click", () =>
        setMenuOpen(!sidebar.classList.contains("open"))
    );

    backdrop.addEventListener("click", () => setMenuOpen(false));

    /* picking a page closes the menu */
    sidebar.addEventListener("click", event => {

        if (event.target.closest("a")) {
            setMenuOpen(false);
        }
    });

    document.addEventListener("keydown", event => {

        if (event.key === "Escape" && sidebar.classList.contains("open")) {

            setMenuOpen(false);

            button.focus();
        }
    });

    /* back to a wide screen: no menu left open */
    const wide = window.matchMedia("(min-width: 901px)");

    const onWide = event => {
        if (event.matches) {
            setMenuOpen(false);
        }
    };

    if (wide.addEventListener) {
        wide.addEventListener("change", onWide);
    } else if (wide.addListener) {
        wide.addListener(onWide);
    }
}

/* every app page (the ones with a sidebar): check access, then build the menu */
if (document.querySelector(".sidebar")) {

    if (guardPageAccess()) {
        setupSidebar();
        setupMobileMenu();
        showGuestNotice();
    }

    /* Back can show a page kept in memory without running it again:
       check once more that someone is still signed in */
    window.addEventListener("pageshow", event => {

        if (event.persisted && !localStorage.getItem("username")) {
            window.location.replace("welcome.html");
        }
    });
}