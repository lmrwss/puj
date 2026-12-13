/* ==================================
   EMAIL CHECKS FOR CREATE ACCOUNT

   While typing (works offline):
   - common misspellings of big providers
     ("juan@gmial.com" -> "Did you mean juan@gmail.com?")
   - the address is shaped like an email
   - the email does not already have an account on this phone
   - Gmail addresses follow Gmail's rules: 6 to 30
     letters, numbers and periods before the @

   That the address is really the person's own is checked
   after Create Account, with a code sent to it (js/email-code.js).
================================== */

const EMAIL_SHAPE = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;

const GMAIL_DOMAINS = ["gmail.com", "googlemail.com"];

/* real providers, never called misspellings */
const KNOWN_EMAIL_DOMAINS = [
    "gmail.com", "googlemail.com",
    "yahoo.com", "yahoo.com.ph", "ymail.com", "rocketmail.com",
    "outlook.com", "outlook.ph", "hotmail.com", "live.com", "msn.com",
    "icloud.com", "me.com", "mac.com",
    "mail.com", "email.com", "gmx.com", "aol.com",
    "proton.me", "protonmail.com", "zoho.com", "yandex.com"
];

/* misspellings of these are pointed out */
const POPULAR_EMAIL_DOMAINS = [
    "gmail.com", "yahoo.com", "outlook.com", "hotmail.com", "icloud.com"
];

/* letters to add, remove, change or swap to turn a into b */
function editDistance(a, b) {

    const rows = [];

    for (let i = 0; i <= a.length; i++) {

        rows.push([i]);

        for (let j = 1; j <= b.length; j++) {

            if (i === 0) {
                rows[0].push(j);
                continue;
            }

            const change = a[i - 1] === b[j - 1] ? 0 : 1;

            let best = Math.min(
                rows[i - 1][j] + 1,
                rows[i][j - 1] + 1,
                rows[i - 1][j - 1] + change
            );

            if (i > 1 && j > 1 && a[i - 1] === b[j - 2] && a[i - 2] === b[j - 1]) {
                best = Math.min(best, rows[i - 2][j - 2] + 1);
            }

            rows[i].push(best);
        }
    }

    return rows[a.length][b.length];
}

/* "gmial.com" -> "gmail.com"; "" when the domain looks fine */
function suggestEmailDomain(domain) {

    if (KNOWN_EMAIL_DOMAINS.includes(domain)) {
        return "";
    }

    /* gmail.co, gmail.com.ph, gmail (no ending) */
    if (domain.includes("gmail")) {
        return "gmail.com";
    }

    if (POPULAR_EMAIL_DOMAINS.includes(domain + ".com")) {
        return domain + ".com";
    }

    let best = "";
    let bestDistance = 3;   /* at most 2 typing mistakes */

    POPULAR_EMAIL_DOMAINS.forEach(known => {

        const distance = editDistance(domain, known);

        if (distance < bestDistance) {
            best = known;
            bestDistance = distance;
        }
    });

    return best;
}

/* Gmail's own rules for the part before the @; "" when it follows them */
function gmailUsernameProblem(name) {

    if (!/^[A-Za-z0-9.]+$/.test(name)) {
        return "A Gmail address only has letters, numbers and periods (.) before the @.";
    }

    if (/^\.|\.$|\.\./.test(name)) {
        return "A Gmail address can't start or end with a period, or have two periods in a row.";
    }

    if (name.length < 6) {
        return "A Gmail address has at least 6 characters before the @.";
    }

    if (name.replace(/\./g, "").length > 30) {
        return "A Gmail address has at most 30 characters before the @.";
    }

    return "";
}

/* The accounts saved in this browser */
function readSavedAccounts() {

    try {
        return JSON.parse(localStorage.getItem("users")) || [];
    } catch (error) {
        return [];
    }
}

/* The account that already uses this email, if any */
function findAccountWithEmail(email, users) {

    const wanted = String(email || "").trim().toLowerCase();

    if (wanted === "") {
        return null;
    }

    return users.find(user =>
        String(user.email || "").trim().toLowerCase() === wanted
    ) || null;
}

/*
   What the typed email is:
   empty | typo | invalid | taken | gmail-rules | gmail | ok
   ("gmail": a Gmail address that follows Gmail's rules;
   "gmail" and "ok" can both be used)
*/
function checkSignUpEmail(text, users) {

    const email = String(text || "").trim();

    if (email === "") {
        return { status: "empty" };
    }

    const at = email.lastIndexOf("@");
    const name = at > 0 ? email.slice(0, at) : "";
    const domain = at > 0 ? email.slice(at + 1).toLowerCase() : "";

    if (name !== "" && domain !== "" && !/[\s@]/.test(domain)) {

        const better = suggestEmailDomain(domain);

        if (better) {
            return { status: "typo", suggestion: name + "@" + better };
        }
    }

    if (!EMAIL_SHAPE.test(email)) {
        return { status: "invalid" };
    }

    const account = findAccountWithEmail(email, users);

    if (account) {
        return { status: "taken", account };
    }

    if (GMAIL_DOMAINS.includes(domain)) {

        const problem = gmailUsernameProblem(name);

        return problem
            ? { status: "gmail-rules", message: problem }
            : { status: "gmail" };
    }

    return { status: "ok" };
}

/* ==================================
   THE EMAIL BOX ON THE PAGE
================================== */

/*
   options:
     input       the email <input>
     message     the <small> under it
     getUsers    () => the accounts on this phone (default: saved accounts)
*/
function setupSignUpEmail(options) {

    const { input, message } = options;

    const getUsers = options.getUsers || readSavedAccounts;

    let typingTimer = null;
    let shownStatus = "empty";    /* the case the message is about */

    /* ---------- messages ---------- */

    function say(type, ...parts) {

        message.textContent = "";
        message.className = "error-message email-status " + type;

        parts.forEach(part => message.append(part));

        input.classList.toggle("input-error", type === "is-error");
    }

    /* Makes a clickable link for the message under the email box */
    function link(text, onClick, href) {

        const a = document.createElement("a");

        a.textContent = text;
        a.href = href || "#";

        if (onClick) {
            a.addEventListener("click", event => {
                event.preventDefault();
                onClick();
            });
        }

        return a;
    }

    /* Says the email is already used and how to sign in to that account */
    function sayTaken(account) {

        /* made with Google or Facebook and no password */
        const social = typeof accountHasPassword === "function" && !accountHasPassword(account);
        const service = account.signInWith || "Google";

        say(
            "is-error",
            social
                ? "This email address already has an account made with " + service + ". "
                : "This email address already has an account. ",
            link(
                social ? "Continue with " + service : "Sign in instead",
                null,
                social ? "welcome.html" : "login.html"
            )
        );
    }

    /* ---------- the check ---------- */

    /* strict: also complain about a half-typed address (leaving the box, Create Account).
       Returns true when the email can be used. */
    function check(strict) {

        const result = checkSignUpEmail(input.value, getUsers());

        shownStatus = result.status;

        switch (result.status) {

            case "empty":
                say("", "");
                return false;

            case "typo":
                say(
                    "is-error",
                    "Did you mean ",
                    link(result.suggestion, () => {
                        input.value = result.suggestion;
                        check(false);
                        input.focus();
                    }),
                    "?"
                );
                return false;

            case "invalid":
                say(strict ? "is-error" : "", strict ? "Enter a valid email address, like juan@gmail.com." : "");
                return false;

            case "taken":
                sayTaken(result.account);
                return false;

            case "gmail-rules":
                say("is-error", result.message);
                return false;

            default:    /* "gmail" or "ok" */
                say("", "");
                return true;
        }
    }

    /* ---------- events ---------- */

    input.addEventListener("input", () => {

        clearTimeout(typingTimer);

        /* "already has an account" right away; the rest after a short pause */
        const quick = checkSignUpEmail(input.value, getUsers()).status;

        if (quick === "taken" || quick === "empty") {
            check(false);
            return;
        }

        /* a message about another case or address would be out of date: clear it now */
        if (quick !== shownStatus) {
            shownStatus = "";
            say("", "");
        }

        typingTimer = setTimeout(() => check(false), 600);
    });

    input.addEventListener("blur", () => {

        clearTimeout(typingTimer);

        if (input.value.trim() !== "") {
            check(true);
        }
    });

    return {

        /* Create Account: true when the email can be used */
        isReady: () => {
            clearTimeout(typingTimer);
            return check(true);
        },

        recheck: () => check(false)
    };
}
