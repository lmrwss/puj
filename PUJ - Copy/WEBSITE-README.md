# JeepSync website: phones and offline use

The website now does what the Java app does, and drivers can use it on a
phone with no signal.

## Same features as the Java app

| Page | What it does |
|---|---|
| Trip Viewer | record, **edit**, delete (asks first), search, filter by passenger type, **sort** (From or To in fare matrix order, never A–Z; newest, oldest, fare high/low) |
| Expense Viewer | add, **edit**, delete (asks first), payment method, reference no. (EXP-0001...), search, sort, total and today's total, CSV export |
| Sign In / Create Account / Profile | **Show/Hide** password; passwords are saved as a SHA-256 hash with a random salt, never as typed (`js/auth.js`). Accounts made before this are converted the next time they sign in. |
| Create Account / Profile | **One account per email address.** While you type, Create Account says when the email already has an account (with a link to Sign In, or to Continue with Google/Facebook for accounts made that way). Accounts are saved on each phone, so it only knows the accounts on that phone. |
| Create Account | **Email check while typing** (`js/email-check.js`): "Did you mean …@gmail.com?" for misspelled providers, and Gmail's own rules (6–30 letters, numbers and periods). |
| Create Account / Profile | **Email code** (`js/email-code.js`): the account is only made, or a new email only saved, after the code emailed to the address is typed back (see below). |

## Email code on Create Account and Profile

After **Create Account** is pressed and the form is filled in correctly, the page shows
**Check your email** and emails a 6-digit code to the address. The account is saved only
after the right code is typed (**Verify & Create Account**). This shows the address is
real **and** belongs to the person signing up.

- **Resend code** works again after 60 seconds (the countdown shows on the link).
- **Use a different email** goes back to the form, as it was left.
- Changing the email on the **Profile** page asks for a code sent to the new address.
- **Continue with Google / Facebook** skip the code: those already confirm the address.
- Accounts made before this keep working; nothing is asked of them.
- Sign-up needs internet at that moment (the code has to be emailed). Everything after
  works offline.
- The Java app does the same (`EmailCode`, `EmailCodeBox`).

The codes are sent and checked by **Supabase Auth** (free). Only the email address is
sent; the accounts themselves stay on each phone. Supabase keeps a list of the addresses
that were sent a code; Delete Account does not remove an address from that list (remove
it in the Supabase dashboard under **Authentication → Users** if someone asks).

It needs a free Supabase project (one time, about 15 minutes):

1. Go to **supabase.com**, sign in and click **New project**. Name it `JeepSync`,
   choose the **Southeast Asia (Singapore)** region, set a database password (keep it
   to yourself) and click **Create new project**.
2. **Authentication → Sign In / Providers → Email**: **Enable Email provider** on,
   **Confirm email** on, **Email OTP Length** `6`, **Email OTP Expiration** `600`
   seconds. Save.
3. **Authentication → Emails → Templates**: in both **Confirm signup** and
   **Magic Link**, make the body show the code, for example
   `Your JeepSync code is {{ .Token }}. It expires in 10 minutes.` Save each.
4. **Authentication → Emails → SMTP Settings**: Supabase's own sender only allows a few
   emails an hour, so turn on **custom SMTP**. For a Gmail account made for JeepSync:
   host `smtp.gmail.com`, port `465`, username the Gmail address, password a Google
   **App Password** (Google Account → Security → 2-Step Verification → App passwords).
   Type these into Supabase yourself; they never go in the website files.
5. **Project Settings → API Keys** (or **Data API**): copy the **Project URL** and the
   **publishable** key (`sb_publishable_…`, or the older **anon** key). Both are public.
   Never use the **secret** / **service_role** key.
6. Put them in `js/email-code.js`:
   `const SUPABASE = { url: "https://abcdefgh.supabase.co", key: "sb_publishable_..." };`
   and in the Java app's `src/jeepsync/service/EmailCode.java` (`PROJECT_URL`,
   `PUBLISHABLE_KEY`). Then publish the site again.

Until they are filled in, no code is asked for and Create Account works as before.

## Continue with Google (real Google accounts)

"Continue with Google" on the Welcome page uses Google's own sign-in, so it
only works with a real, existing Google account:

- If a JeepSync account already uses that Gmail address, it signs into it.
- Otherwise the person picks Commuter, Driver or Owner once and an account is made.
  It has no password; they can set one on the Profile page ("Set a Password").
- It needs internet at that moment. Everything after works offline.

It needs a free **Client ID** from Google (one time, about 10 minutes):

1. Go to **console.cloud.google.com** and sign in with any Google account.
   Create a project named `JeepSync`.
2. Open **Google Auth Platform** (APIs & Services → OAuth consent screen) and click
   **Get started**: app name `JeepSync`, your email as support email,
   audience **External**, your email as contact → **Create**.
3. Go to **Clients → Create client**: type **Web application**, name `JeepSync website`.
   Under **Authorized JavaScript origins** add:
   - `https://jeepsync-tanauan.netlify.app`
   - `http://localhost:5500`
   - `http://localhost`

   Click **Create** and copy the **Client ID** (it ends in `.apps.googleusercontent.com`).
   A Client ID is not a secret; it is meant to be in the website.
4. Go to **Branding**. Google needs these before it lets you publish:
   - **Application home page:** `https://jeepsync-tanauan.netlify.app`
   - **Application privacy policy link:** `https://jeepsync-tanauan.netlify.app/privacy.html`
   - **Authorized domains:** `jeepsync-tanauan.netlify.app`

   Leave **App logo** empty (a logo makes Google review the app first) and the
   Terms of Service link empty. Click **Save**.
5. Go to **Audience** and click **Publish app**, so any Google account can sign in
   (while it says "Testing", only the test users you list there can).
6. Put the Client ID in `js/google-signin.js`:
   `clientId: "1234567890-abc123.apps.googleusercontent.com"`, then publish the site again.

Until then the button says Google sign-in isn't set up yet.
The privacy policy is `privacy.html` (linked from the Welcome page and About page).

## Continue with Facebook (real Facebook accounts)

"Continue with Facebook" works the same way as Google (`js/facebook-signin.js`):
it signs into the JeepSync account linked to that Facebook account or using the
same email, or makes a new one after the person picks Commuter, Driver or Owner.
Facebook may not share an email; the account is still made, without one.

It needs a free **App ID** from Meta (one time, about 15 minutes):

1. Go to **developers.facebook.com**, sign in with Facebook and click
   **My Apps → Create App**. Name it `JeepSync`, and for the use case choose
   **Authenticate and request data from users with Facebook Login**.
   Skip connecting a business portfolio, then **Create app**.
2. Open **Use cases → Authentication and account creation → Customize** and
   click **Add** next to **email** (`public_profile` is already there).
3. In that use case's **Settings** (Facebook Login settings):
   - **Login with the JavaScript SDK:** Yes
   - **Allowed Domains for the JavaScript SDK:** `https://jeepsync-tanauan.netlify.app/`
4. Open **App settings → Basic**:
   - **App domains:** `jeepsync-tanauan.netlify.app`
   - **Privacy policy URL:** `https://jeepsync-tanauan.netlify.app/privacy.html`
   - **User data deletion → Data deletion instructions URL:**
     `https://jeepsync-tanauan.netlify.app/privacy.html#delete`
   - **Category:** Utilities (or Travel). If it asks for an app icon, upload `icons/icon-512.png`.
   - At the bottom, **Add platform → Website**, Site URL `https://jeepsync-tanauan.netlify.app/`.
   Click **Save changes**.
5. Click **Publish** (left menu) so any Facebook account can sign in. While the app
   is unpublished, only people with a role on the app (you) can.
6. Copy the **App ID** (top of the dashboard). It is not a secret. Put it in
   `js/facebook-signin.js`: `appId: "1234567890123456"`, then publish the site again.

Until then the button says Facebook sign-in isn't set up yet. Never put the
**App Secret** in the website.

## Delete Account

Signed-in accounts can delete themselves on the Profile page (Java app and website).
It asks for the password (accounts made with Google or Facebook that have no password
type their username instead), then asks once more. It removes the account, its trips,
expenses and the daily reports it saved. If an owner is deleted, drivers who chose them
have no owner until they choose a new one, and reports they saved stay with them.

## On a phone

- Below 900px wide the sidebar becomes a slide-in menu (☰ button in the blue top bar).
  It has the same design as the computer sidebar.
- Trips and expenses show as cards, so Edit and Delete are in reach.
- The app can be installed on the home screen and opens without internet.

## Putting it on the phones (one time, needs internet)

Service workers (what makes the app work offline) only run from an `https://` address,
so the website has to be hosted once:

1. Upload these files to any free static host (GitHub Pages, Netlify, Cloudflare Pages):
   all `.html` files, `style.css`, `sw.js`, `manifest.webmanifest`, and the `js/` and `icons/` folders.
   Leave out `src/`, `bin/`, `lib/`, `data/`, `java-original-backup/`, `.vscode/` and
   `run.bat` (those are the Java app).
2. On each phone, open the link in Chrome while online, then **⋮ menu → Add to Home screen**
   (or **Install app**).
3. Open it once. From then on it opens from the home screen with or without signal.

When you change a file later, raise `CACHE_VERSION` in `sw.js` (for example to `jeepsync-v2`)
so phones replace their saved copy the next time they are online.

## Where the data lives

Everything (accounts, trips, expenses, reports) is saved **on that phone only**, in the
browser's storage. Nothing is sent to a server, except the email address when a code is
emailed to it. Clearing Chrome's site data, or
uninstalling the app, deletes the records, so save a records file now and then as a backup.

## Moving records between phones (Report Viewer)

Records travel as a small `.json` file, sent by Bluetooth, Messenger, email or USB cable.
Bluetooth and a cable need no signal.

| Who | Button | What it does |
|---|---|---|
| Owner | **Save Owner File** | Saves the owner's name and boundary fee. Send it to your drivers. |
| Driver | **Open File** (the owner file) | Sets that owner as your jeepney owner, with their fee. |
| Driver | **Save Records File** | Saves your trips, expenses and saved reports. Send it to your owner. |
| Owner | **Open Driver File** | The driver's jeepney shows in your reports. Opening a newer file from the same driver updates it. |
| Owner | **Remove** (next to a driver) | Deletes that driver's copied records from your phone. Their saved reports stay. |
| Driver | **Open File** (your own records file) | Restores your records, for example on a new phone (sign up with the same username first). |

- Files never contain passwords or email addresses. An account copied from a file cannot
  be signed into on the other phone.
- Every file is checked before anything is saved. The phone shows what is in it and asks
  first, and it warns when a file is older than the last one opened.
- The owner sees the records as of the moment the driver saved the file. Send a new file
  at the end of each shift.

## Testing on the computer

`http://localhost:5500` (the `jeepsync` preview) works the same way, offline mode included.
Opening the `.html` files straight from the folder also works, but without the offline mode.
