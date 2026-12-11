/* ==================================
   SIGN IN WITH GOOGLE (Welcome page)
   Uses Google Identity Services: Google's own button signs the
   person in with their real Google account and gives JeepSync a
   signed "ID token" holding their Google id, name and email.

   - A JeepSync account already linked to that Google account,
     or using the same Gmail address, is signed in.
   - Otherwise the person picks their account type once and a
     new account is created (it has no JeepSync password).

   Needs internet for this step only. Everything after works
   offline as usual. The Client ID comes from Google Cloud
   Console (steps in WEBSITE-README.md).
================================== */

const JEEPSYNC_GOOGLE = {
    /* e.g. "1234567890-abc123.apps.googleusercontent.com" */
    clientId: "1093079902125-rr2m3bsdgs8c5voqgp14s46hu75um6rn.apps.googleusercontent.com"
};

const GOOGLE_SCRIPT_URL = "https://accounts.google.com/gsi/client";

const GOOGLE_ROLES = ["Commuter", "Driver", "Owner"];

/* Shows a message under the Google button */
function googleMessage(text, type) {

    const message = document.getElementById("googleMessage");

    if (message) {
        message.textContent = text;
        message.className = "form-message google-message " + (type || "");
    }
}

/* the plain button shown until Google's own button is ready */
function setupGoogleFallback() {

    const fallback = document.getElementById("googleFallbackBtn");

    if (!fallback) {
        return;
    }

    fallback.addEventListener("click", () => {

        if (!JEEPSYNC_GOOGLE.clientId) {
            googleMessage("Google sign-in isn't set up yet. Use Sign In, Create Account or Continue as Guest.", "info");
        } else if (!navigator.onLine) {
            googleMessage("Connect to the internet to continue with Google. Your other options work offline.", "info");
        } else {
            googleMessage("Google sign-in could not load. Check your connection and try again.", "error");
        }
    });
}

/* Loads Google's script and draws its sign-in button */
function loadGoogleButton() {

    if (!JEEPSYNC_GOOGLE.clientId || !navigator.onLine) {
        return;
    }

    const script = document.createElement("script");

    script.src = GOOGLE_SCRIPT_URL;
    script.async = true;
    script.defer = true;

    script.onload = () => {

        const holder = document.getElementById("googleSignIn");

        if (!holder || !window.google || !google.accounts || !google.accounts.id) {
            return;
        }

        google.accounts.id.initialize({
            client_id: JEEPSYNC_GOOGLE.clientId,
            callback: handleGoogleCredential,
            ux_mode: "popup",
            auto_select: false
        });

        holder.innerHTML = "";

        google.accounts.id.renderButton(holder, {
            type: "standard",
            theme: "outline",
            size: "large",
            text: "continue_with",
            shape: "rectangular",
            logo_alignment: "center",
            width: Math.min(400, Math.max(200, holder.clientWidth || 320))
        });
    };

    document.head.appendChild(script);
}

/* the middle part of a JWT is base64url-encoded JSON (UTF-8) */
function readGoogleToken(token) {

    const part = String(token).split(".")[1] || "";
    const base64 = part.replace(/-/g, "+").replace(/_/g, "/");

    const binary = atob(base64 + "===".slice((base64.length + 3) % 4));

    const bytes = Uint8Array.from(binary, character => character.charCodeAt(0));

    return JSON.parse(new TextDecoder().decode(bytes));
}

/* the token must be for this site, from Google, not expired, with a verified email */
function checkGoogleToken(payload) {

    if (!payload || payload.aud !== JEEPSYNC_GOOGLE.clientId) {
        return "This Google sign-in was not meant for JeepSync.";
    }

    if (payload.iss !== "accounts.google.com" && payload.iss !== "https://accounts.google.com") {
        return "This sign-in did not come from Google.";
    }

    if (!payload.exp || payload.exp * 1000 < Date.now()) {
        return "This Google sign-in has expired. Please try again.";
    }

    if (!payload.sub || !payload.email || payload.email_verified !== true) {
        return "Your Google account's email address is not verified.";
    }

    return "";
}

/* The accounts saved in this browser */
function readUsers() {

    try {
        return JSON.parse(localStorage.getItem("users")) || [];
    } catch (error) {
        return [];
    }
}

/* "Juan.Dela-Cruz@gmail.com" -> "juan_dela_cruz" (or juan_dela_cruz2, ...) */
function usernameFromEmail(email, users) {

    const base =
        (String(email).split("@")[0].toLowerCase().replace(/[^a-z0-9_]+/g, "_").replace(/^_+|_+$/g, "") || "user")
            .slice(0, 16);

    const taken = name =>
        name === "guest" || users.some(user => String(user.username).toLowerCase() === name);

    let name = base;

    for (let number = 2; taken(name); number++) {
        name = base + number;
    }

    return name;
}

/* Signs in as this account and opens the dashboard */
function signInAs(user) {

    /* a guest's temporary records go, like logging out */
    Object.keys(sessionStorage)
        .filter(key => key.startsWith("jeepsync:guest:"))
        .forEach(key => sessionStorage.removeItem(key));

    localStorage.setItem("username", user.username);
    localStorage.setItem("fullname", user.fullname || user.username);
    localStorage.setItem("role", user.role);

    /* signed in: the Dashboard opens the app tour if this
       account hasn't seen it yet (js/tutorial.js) */
    sessionStorage.setItem("jeepsync:tourStart", "1");

    window.location.href = "dashboard.html";
}

/* first Google sign-in: which kind of account? resolves to a role or null */
function askGoogleRole(name) {

    return new Promise(resolve => {

        const overlay = document.createElement("div");

        overlay.className = "app-dialog-overlay";

        overlay.innerHTML = `
            <div class="app-dialog" role="dialog" aria-modal="true" aria-labelledby="googleRoleTitle">
                <h2 id="googleRoleTitle"></h2>
                <p>Choose your account type. You only do this once.</p>
                <div class="role-choices">
                    ${GOOGLE_ROLES.map(role => `<button type="button" data-role="${role.toLowerCase()}">${role}</button>`).join("")}
                </div>
                <div class="app-dialog-actions">
                    <button type="button" class="app-dialog-cancel" data-role="">Cancel</button>
                </div>
            </div>
        `;

        overlay.querySelector("#googleRoleTitle").textContent =
            "Welcome, " + name + "!";

        const close = role => {
            overlay.remove();
            resolve(role || null);
        };

        overlay.addEventListener("click", event => {

            const button = event.target.closest("[data-role]");

            if (button) {
                close(button.dataset.role);
            } else if (event.target === overlay) {
                close(null);
            }
        });

        overlay.addEventListener("keydown", event => {
            if (event.key === "Escape") {
                close(null);
            }
        });

        document.body.appendChild(overlay);

        /* roles are saved in lowercase, like Create Account does */
        overlay.querySelector("[data-role='commuter']").focus();
    });
}

/* Google calls this after the person signs in */
async function handleGoogleCredential(response) {

    let payload;

    try {
        payload = readGoogleToken(response && response.credential);
    } catch (error) {
        googleMessage("Google sign-in failed. Please try again.", "error");
        return;
    }

    const problem = checkGoogleToken(payload);

    if (problem) {
        googleMessage(problem, "error");
        return;
    }

    const users = readUsers();
    const email = String(payload.email).toLowerCase();

    const existing =
        users.find(user => user.googleSub === payload.sub) ||
        users.find(user => String(user.email || "").toLowerCase() === email);

    if (existing) {

        /* first time with Google on this account: link it */
        if (!existing.googleSub) {
            existing.googleSub = payload.sub;
            localStorage.setItem("users", JSON.stringify(users));
        }

        signInAs(existing);
        return;
    }

    const name = String(payload.name || payload.given_name || email.split("@")[0]).slice(0, 80);

    const role = await askGoogleRole(name);

    if (!role) {
        googleMessage("Sign-in cancelled. No account was created.", "info");
        return;
    }

    const account = {
        fullname: name,
        /* the name's parts for Edit Profile (js/names.js splits the
           full name instead when Google gives none) */
        lastName: String(payload.family_name || "").trim().slice(0, 60),
        firstName: String(payload.given_name || "").trim().slice(0, 60),
        middleInitial: "",
        email,
        username: usernameFromEmail(email, users),
        role,
        createdAt: new Date().toLocaleDateString(),
        googleSub: payload.sub,
        signInWith: "Google"
    };

    users.push(account);

    localStorage.setItem("users", JSON.stringify(users));

    signInAs(account);
}

setupGoogleFallback();

loadGoogleButton();
