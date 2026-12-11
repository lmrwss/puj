/* ==================================
   JEEPSYNC OFFLINE SUPPORT
   Starts sw.js, which saves the pages on the phone so
   JeepSync opens without internet, and says when the
   phone goes offline or back online.
   (Service workers need https://, or localhost while testing.)
================================== */

/* start sw.js once the page has loaded (browsers without it just skip this) */
if ("serviceWorker" in navigator) {

    window.addEventListener("load", () => {

        navigator.serviceWorker
            .register("sw.js")
            .catch(() => {
                /* opened from a file or plain http: works, just not offline */
            });
    });
}

/* a short message at the bottom of the screen: app.js's showToast on
   the app pages; Welcome, Sign In and Create Account get the same look */
function showConnectionMessage(message, type) {

    if (typeof showToast === "function") {
        showToast(message, type);
        return;
    }

    /* same box as showToast in js/app.js (style.css .app-toast) */
    let toast = document.getElementById("appToast");

    if (!toast) {
        toast = document.createElement("div");
        toast.id = "appToast";
        toast.setAttribute("role", "status");
        toast.setAttribute("aria-live", "polite");
        document.body.appendChild(toast);
    }

    toast.textContent = message;
    toast.className = "app-toast " + (type || "success") + " show";

    /* hides itself after 4 seconds */
    clearTimeout(toast.hideTimer);
    toast.hideTimer = setTimeout(() => toast.classList.remove("show"), 4000);
}

/* the phone lost its signal */
window.addEventListener("offline", () => {

    showConnectionMessage(
        "You're offline. JeepSync still works and keeps your records on this phone.",
        "info"
    );
});

/* the signal is back */
window.addEventListener("online", () => {

    showConnectionMessage("Back online.", "success");
});

/* ==================================
   INSTALL JEEPSYNC BUTTON
   Android Chrome (and Edge, Samsung Internet, computers):
   when the site can be installed, the browser fires
   "beforeinstallprompt"; the Install button then opens the
   browser's own install box.
   The bar now always says what happened:
     - "Installing..." after Install is accepted, then
       "installed" when the browser finishes;
     - the menu steps when the box was closed, didn't open,
       or isn't offered by this browser.
   iPhone Safari has no install box, so the bar says how instead.
   The bar never shows inside the installed app, and "Not now"
   hides it for 3 days.
================================== */

/* where "Not now" saves until when the bar stays hidden */
const INSTALL_LATER_KEY = "jeepsync:installLater";

const INSTALL_LATER_DAYS = 3;

/* the browser's install box, kept for the Install button (usable once) */
let installPrompt = null;

/* true once the browser says it finished installing JeepSync */
let installedNow = false;

/* true inside the installed app (opened from the home screen) */
function isInstalledApp() {

    return window.matchMedia("(display-mode: standalone)").matches ||
        navigator.standalone === true;
}

/* True on iPhone or iPad (they install from the Share menu) */
function isIPhone() {

    return /iphone|ipad|ipod/i.test(navigator.userAgent);
}

/* true while "Not now" is still in effect */
function installWasPostponed() {

    try {
        const until = Number(localStorage.getItem(INSTALL_LATER_KEY));
        return until > Date.now();
    } catch (error) {
        return false;
    }
}

/* Removes the install bar from the page */
function hideInstallBar() {

    const bar = document.getElementById("installBar");

    if (bar) {
        bar.remove();
    }
}

/* "Not now": hide the bar for 3 days */
function postponeInstall() {

    try {
        localStorage.setItem(
            INSTALL_LATER_KEY,
            String(Date.now() + INSTALL_LATER_DAYS * 24 * 60 * 60 * 1000)
        );
    } catch (error) {
        /* private mode: it just shows again next time */
    }

    hideInstallBar();
}

/* how to install from this browser's own menu */
function installStepsText() {

    const agent = navigator.userAgent;

    if (isIPhone()) {
        return "tap <strong>Share</strong>, then <strong>Add to Home Screen</strong>.";
    }

    if (/SamsungBrowser/i.test(agent)) {
        return "tap the <strong>☰ menu</strong>, then <strong>Add page to</strong> → <strong>Home screen</strong>.";
    }

    if (/Android/i.test(agent)) {
        return "tap the <strong>⋮ menu</strong> (top right), then <strong>Install app</strong> " +
               "or <strong>Add to Home screen</strong>.";
    }

    if (/Edg\//i.test(agent)) {
        return "click the <strong>… menu</strong>, then <strong>Apps</strong> → " +
               "<strong>Install this site as an app</strong>.";
    }

    if (/Firefox/i.test(agent)) {
        return "open JeepSync in <strong>Chrome</strong> or <strong>Edge</strong>: " +
               "Firefox on a computer can't install web apps.";
    }

    return "click the <strong>install icon</strong> at the right end of the address bar, " +
           "or the <strong>⋮ menu</strong> → <strong>Cast, save and share</strong> → " +
           "<strong>Install JeepSync</strong>.";
}

/* fills the bar: a message and its buttons ([label, class, what it does]) */
function fillInstallBar(bar, message, buttons) {

    bar.innerHTML =
        `<p aria-live="polite">${message}</p>
         <div class="install-actions"></div>`;

    const actions = bar.querySelector(".install-actions");

    buttons.forEach(([label, className, onClick]) => {

        const button = document.createElement("button");

        button.type = "button";
        button.className = className;
        button.textContent = label;
        button.addEventListener("click", onClick);

        actions.appendChild(button);
    });
}

/* the browser menu steps, after the install box couldn't be used */
function showInstallSteps(bar, why) {

    fillInstallBar(
        bar,
        `${why} To install <strong>JeepSync</strong>, ${installStepsText()}`,
        [["Close", "install-later", hideInstallBar]]
    );
}

/* Install was accepted: the browser now adds the app */
function showInstalling(bar) {

    fillInstallBar(
        bar,
        "<strong>Installing JeepSync…</strong> Its icon appears on your home screen " +
        "(or in your apps list) in a moment.",
        [["Close", "install-later", hideInstallBar]]
    );
}

/* the Install button: open the browser's install box and say how it went */
async function startInstall(bar, button) {

    /* no install box from this browser right now: say how instead */
    if (!installPrompt) {
        showInstallSteps(bar, "This browser didn't offer its install box.");
        return;
    }

    /* the box can only be opened once */
    const prompt = installPrompt;

    installPrompt = null;

    button.disabled = true;
    button.textContent = "Opening…";

    let outcome = "";

    try {
        await prompt.prompt();
        const choice = await prompt.userChoice;
        outcome = choice ? choice.outcome : "";
    } catch (error) {
        outcome = "failed";
    }

    /* the bar may have been closed meanwhile */
    if (!document.body.contains(bar)) {
        return;
    }

    if (outcome === "accepted") {
        showInstalling(bar);
    } else if (outcome === "dismissed") {
        showInstallSteps(bar, "Install was cancelled.");
    } else {
        showInstallSteps(bar, "The install box didn't open.");
    }
}

/* mode: "prompt" (Install button) or "ios" (steps) */
function showInstallBar(mode) {

    /* not inside the app, not after "Not now", and only one bar;
       the About page has its own Install box instead of the bar */
    if (isInstalledApp() || installWasPostponed() ||
        document.getElementById("installBar") ||
        document.getElementById("aboutInstall")) {
        return;
    }

    const bar = document.createElement("div");

    bar.id = "installBar";
    bar.className = "install-bar";
    bar.setAttribute("role", "region");
    bar.setAttribute("aria-label", "Install JeepSync");

    if (mode === "ios") {

        /* iPhone: only the steps */
        fillInstallBar(
            bar,
            `<strong>Install JeepSync</strong> on this iPhone: ${installStepsText()}
             It then works without signal.`,
            [["Not now", "install-later", postponeInstall]]
        );

    } else {

        /* Android / computer: Not now + Install */
        fillInstallBar(
            bar,
            "<strong>Install JeepSync</strong> on this device. " +
            "It opens like an app and works without signal.",
            [
                ["Not now", "install-later", postponeInstall],
                ["Install", "install-now", event => startInstall(bar, event.currentTarget)]
            ]
        );
    }

    document.body.appendChild(bar);
}

/* the browser says the site can be installed */
window.addEventListener("beforeinstallprompt", event => {

    /* keep the browser's box for our own Install button */
    event.preventDefault();

    installPrompt = event;

    showInstallBar("prompt");

    updateAboutInstall();
});

/* the browser finished installing */
window.addEventListener("appinstalled", () => {

    installPrompt = null;

    installedNow = true;

    updateAboutInstall();

    const bar = document.getElementById("installBar");

    /* say so in the bar, then close it after 8 seconds */
    if (bar) {

        fillInstallBar(
            bar,
            "<strong>JeepSync is installed.</strong> Open it from your home screen or apps list.",
            [["Close", "install-later", hideInstallBar]]
        );

        setTimeout(hideInstallBar, 8000);

    } else {

        showConnectionMessage("JeepSync is installed. Open it from your home screen.", "success");
    }
});

/* iPhone: show the steps once the page has loaded */
if (isIPhone() && !isInstalledApp()) {

    window.addEventListener("load", () => showInstallBar("ios"));
}

/* ==================================
   DOWNLOAD THE APP (About page, #aboutInstall)
   Always on the About page, even after "Not now".
   The Download app button:
     - opens the browser's install box when it offers one
       (Android Chrome, Edge, Samsung Internet, computers);
     - otherwise (iPhone, Firefox, already installed...)
       shows this browser's own menu steps under it.
   Inside the installed app, or right after installing,
   the box says JeepSync is installed and has no button.
================================== */

/* the box's parts, or null on pages without it */
function aboutInstallParts() {

    const box = document.getElementById("aboutInstall");

    if (!box) {
        return null;
    }

    return {
        status: box.querySelector(".install-status"),
        button: box.querySelector(".about-install-btn"),
        label: box.querySelector(".install-label"),
        help: box.querySelector(".install-help")
    };
}

/* the line under the button ("" hides it) */
function setAboutHelp(help, message) {

    help.innerHTML = message;
    help.hidden = !message;
}

/* Shows "installed" in the installed app, or the Download app button */
function updateAboutInstall() {

    const parts = aboutInstallParts();

    if (!parts) {
        return;
    }

    const { status, button, label, help } = parts;

    if (isInstalledApp()) {
        status.innerHTML =
            "<strong>You're using the installed JeepSync app.</strong> " +
            "It works offline.";
        button.hidden = true;
        setAboutHelp(help, "");
        return;
    }

    if (installedNow) {
        status.innerHTML =
            "<strong>JeepSync is installed on this device.</strong> " +
            "Open it from your home screen or apps list.";
        button.hidden = true;
        setAboutHelp(help, "");
        return;
    }

    /* ready to download (any steps already shown stay) */
    button.hidden = false;
    button.disabled = false;
    label.textContent = "Download app";
}

/* the Download app button: open the browser's install box, or say how */
async function installFromAbout() {

    const { button, label, help } = aboutInstallParts();

    /* no install box from this browser: say how from its menu */
    if (!installPrompt) {
        setAboutHelp(help,
            `To install <strong>JeepSync</strong>, ${installStepsText()} ` +
            "If it's already installed, open it from your home screen or apps list.");
        return;
    }

    /* the box can only be opened once */
    const prompt = installPrompt;

    installPrompt = null;

    button.disabled = true;
    label.textContent = "Opening…";
    setAboutHelp(help, "");

    let outcome = "";

    try {
        await prompt.prompt();
        const choice = await prompt.userChoice;
        outcome = choice ? choice.outcome : "";
    } catch (error) {
        outcome = "failed";
    }

    /* the browser may already have said it finished */
    if (installedNow) {
        updateAboutInstall();
        return;
    }

    if (outcome === "accepted") {
        button.hidden = true;
        setAboutHelp(help,
            "<strong>Installing JeepSync…</strong> Its icon appears on your home screen " +
            "(or in your apps list) in a moment.");
        return;
    }

    /* cancelled or failed: the button now shows the steps */
    button.disabled = false;
    label.textContent = "Download app";

    const why = outcome === "dismissed"
        ? "Install was cancelled."
        : "The install box didn't open.";

    setAboutHelp(help, `${why} To install <strong>JeepSync</strong>, ${installStepsText()}`);
}

/* hooks up the Download the app box, on the page that has one (About) */
function setupAboutInstall() {

    const parts = aboutInstallParts();

    if (!parts) {
        return;
    }

    parts.button.addEventListener("click", installFromAbout);

    updateAboutInstall();
}

/* pwa.js loads with "defer", so the page is usually ready already */
if (document.readyState === "loading") {
    document.addEventListener("DOMContentLoaded", setupAboutInstall);
} else {
    setupAboutInstall();
}

/* ==================================
   STAY ON THE SAME PAGE AFTER A REFRESH
   - Every page remembers that it was the last one open,
     so the bare web address and the home-screen app
     (index.html) open that page again, not the Dashboard.
   - After a refresh (or Back / Forward), the boxes and
     lists you had filled in, and how far down you had
     scrolled, come back.
   Never kept: passwords, email codes, file pickers, the
   edit pop-ups, and anything inside [data-no-keep].
================================== */

/* the last page open (index.html reads it) */
const LAST_PAGE_KEY = "jeepsync:lastPage";

/* this page's file name ("/trip-viewer" counts as "trip-viewer.html") */
const PLACE_PAGE = (() => {

    const name = decodeURIComponent(location.pathname.split("/").pop() || "");

    if (!name) {
        return "index.html";
    }

    return name.includes(".") ? name : name + ".html";
})();

/* where this page's filled-in boxes are kept (this tab only) */
const PLACE_KEY = "jeepsync:place:" + PLACE_PAGE;

/* remember this page as the last one open */
try {
    if (PLACE_PAGE !== "index.html") {
        localStorage.setItem(LAST_PAGE_KEY, PLACE_PAGE);
    }
} catch (error) {
    /* private mode: the app just opens the Dashboard */
}

/* true when this page was opened by Refresh or Back / Forward */
function wasRefreshed() {

    const entry =
        performance.getEntriesByType &&
        performance.getEntriesByType("navigation")[0];

    if (entry) {
        return entry.type === "reload" || entry.type === "back_forward";
    }

    /* older Safari */
    return !!performance.navigation && performance.navigation.type !== 0;
}

/* the boxes and lists worth keeping, in page order */
function keptFields() {

    return Array.from(document.querySelectorAll("input[id], select[id], textarea[id]"))
        .filter(field =>
            !/^(password|hidden|file|submit|button|reset|image)$/i.test(field.type) &&
            field.autocomplete !== "one-time-code" &&
            !field.closest(".app-modal, [role='dialog'], #installBar, [data-no-keep]")
        );
}

/* save every kept box and the scroll position */
function savePlace() {

    const fields = {};

    keptFields().forEach(field => {
        fields[field.id] =
            field.type === "checkbox" || field.type === "radio"
            ? field.checked
            : field.value;
    });

    try {
        sessionStorage.setItem(
            PLACE_KEY,
            JSON.stringify({ fields, scroll: window.scrollY })
        );
    } catch (error) {
        /* storage full or blocked: a refresh just starts fresh */
    }
}

/* put the saved boxes back, each telling the page it changed
   (so fares, tables and destination lists update too) */
function restorePlace() {

    let saved = null;

    try {
        saved = JSON.parse(sessionStorage.getItem(PLACE_KEY));
    } catch (error) {
        saved = null;
    }

    if (!saved || !saved.fields) {
        return;
    }

    /* page order: a "From" choice refills its "To" list first */
    keptFields().forEach(field => {

        if (!(field.id in saved.fields)) {
            return;
        }

        const value = saved.fields[field.id];

        if (field.type === "checkbox" || field.type === "radio") {

            if (field.checked === value) {
                return;
            }

            field.checked = !!value;

        } else {

            if (field.value === value) {
                return;
            }

            /* a list choice that no longer exists stays as the page set it */
            if (field.tagName === "SELECT" &&
                !Array.from(field.options).some(option => option.value === value)) {
                return;
            }

            field.value = value;

            field.dispatchEvent(new Event("input", { bubbles: true }));
        }

        field.dispatchEvent(new Event("change", { bubbles: true }));
    });

    /* back to the same spot (again once pictures have loaded) */
    const scroll = Number(saved.scroll) || 0;

    if (scroll > 0) {
        requestAnimationFrame(() => window.scrollTo(0, scroll));
        window.addEventListener("load", () => window.scrollTo(0, scroll), { once: true });
    }
}

/* keep the saved copy up to date while typing and when leaving */
document.addEventListener("input", savePlace, true);
document.addEventListener("change", savePlace, true);
window.addEventListener("pagehide", savePlace);

/* after Refresh: restore once the page has built its lists
   (this runs after the page's own start-up code) */
if (wasRefreshed()) {

    if (document.readyState === "loading") {
        document.addEventListener("DOMContentLoaded", restorePlace);
    } else {
        restorePlace();
    }

} else {

    /* opened fresh: start clean */
    try {
        sessionStorage.removeItem(PLACE_KEY);
    } catch (error) {
        /* nothing to clear */
    }
}
