/* ==================================
   SIGN IN WITH FACEBOOK (Welcome page)
   Uses Meta's JavaScript SDK: the person signs in with their real
   Facebook account in Facebook's own window, then JeepSync reads
   their Facebook id, name and (if they share it) email.

   - A JeepSync account already linked to that Facebook account,
     or using the same email address, is signed in.
   - Otherwise the person picks their account type once and a
     new account is created (it has no JeepSync password).

   Needs internet for this step only. Everything after works
   offline as usual. The App ID comes from Meta for Developers
   (steps in WEBSITE-README.md).

   Uses googleMessage(), readUsers(), usernameFromEmail(),
   askGoogleRole() and signInAs() from js/google-signin.js,
   which the Welcome page loads first.
================================== */

const JEEPSYNC_FACEBOOK = {
    /* the App ID from developers.facebook.com, e.g. "1234567890123456" */
    appId: "1186068660514254"
};

const FACEBOOK_SDK_URL = "https://connect.facebook.net/en_US/sdk.js";

/* Graph API version (developers.facebook.com/docs/graph-api/changelog) */
const FACEBOOK_API_VERSION = "v26.0";

let facebookReady = false;

/* messages share the line under the sign-in buttons */
function facebookMessage(text, type) {
    googleMessage(text, type);
}

/* Loads Facebook's sign-in script once */
function loadFacebookSdk() {

    if (!JEEPSYNC_FACEBOOK.appId || !navigator.onLine) {
        return;
    }

    window.fbAsyncInit = () => {

        FB.init({
            appId: JEEPSYNC_FACEBOOK.appId,
            cookie: false,
            xfbml: false,
            version: FACEBOOK_API_VERSION
        });

        facebookReady = true;
    };

    const script = document.createElement("script");

    script.src = FACEBOOK_SDK_URL;
    script.async = true;
    script.defer = true;
    script.crossOrigin = "anonymous";

    document.head.appendChild(script);
}

/* the "Continue with Facebook" button */
function facebookLogin() {

    facebookMessage("", "");

    if (!JEEPSYNC_FACEBOOK.appId) {
        facebookMessage("Facebook sign-in isn't set up yet. Use Sign In, Create Account or Continue as Guest.", "info");
        return;
    }

    if (!navigator.onLine) {
        facebookMessage("Connect to the internet to continue with Facebook. Your other options work offline.", "info");
        return;
    }

    if (!facebookReady || !window.FB) {
        facebookMessage("Facebook sign-in could not load. Check your connection and try again.", "error");
        return;
    }

    /* opened straight from the click, so the browser allows the window */
    FB.login(response => {

        if (!response || response.status !== "connected") {
            facebookMessage("Sign-in cancelled. No account was created.", "info");
            return;
        }

        FB.api("/me", { fields: "id,name,email" }, profile => {

            if (!profile || profile.error || !profile.id) {
                facebookMessage("Facebook sign-in failed. Please try again.", "error");
                return;
            }

            handleFacebookProfile(profile);
        });

    }, { scope: "public_profile,email" });
}

/* Uses the Facebook profile to sign in or make the account */
async function handleFacebookProfile(profile) {

    const users = readUsers();
    const email = String(profile.email || "").toLowerCase();

    const existing =
        users.find(user => user.facebookId === profile.id) ||
        (email
            ? users.find(user =>
                !user.facebookId &&
                String(user.email || "").toLowerCase() === email)
            : null);

    if (existing) {

        /* first time with Facebook on this account: link it */
        if (!existing.facebookId) {
            existing.facebookId = profile.id;
            localStorage.setItem("users", JSON.stringify(users));
        }

        signInAs(existing);
        return;
    }

    const name = String(profile.name || "Facebook User").slice(0, 80);

    const role = await askGoogleRole(name);

    if (!role) {
        facebookMessage("Sign-in cancelled. No account was created.", "info");
        return;
    }

    const account = {
        fullname: name,
        email,
        /* from the email, or the name when no email was shared */
        username: usernameFromEmail(email || name, users),
        role,
        createdAt: new Date().toLocaleDateString(),
        facebookId: profile.id,
        signInWith: "Facebook"
    };

    users.push(account);

    localStorage.setItem("users", JSON.stringify(users));

    signInAs(account);
}

loadFacebookSdk();
