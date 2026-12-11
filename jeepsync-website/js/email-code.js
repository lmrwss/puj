/* ==================================
   EMAIL CODES (Supabase Auth)

   Create Account, and changing the email on the Profile page,
   email a code to the address. The account is only made (or the
   email only changed) after that code is typed back, so the
   address is known to be real and the person's own.

   Supabase only sends and checks the code. The accounts
   themselves stay on this device, as before.

   Fill in the project's Project URL and its publishable (anon)
   key; both are public. Never put the secret (service_role)
   key here. While they are empty, no code is asked for.
================================== */

const SUPABASE = {
    url: "https://kqlvjcxuxaygjfagerbi.supabase.co",
    key: "sb_publishable_iAM4U_KqqzeV-JSE3UPOeg_GBEG4Gbl"
};

const EMAIL_CODE_WAIT_MS = 15000;          /* give up on an answer after 15 seconds */
const EMAIL_CODE_RESEND_SECONDS = 60;      /* Supabase allows one code a minute per address */

function emailCodesReady() {
    return SUPABASE.url.trim() !== "" && SUPABASE.key.trim() !== "";
}

/* POST to Supabase Auth: resolves to { status, data } (status 0: no answer) */
async function callSupabaseAuth(path, body) {

    const controller = new AbortController();
    const timer = setTimeout(() => controller.abort(), EMAIL_CODE_WAIT_MS);

    const key = SUPABASE.key.trim();
    const headers = { "Content-Type": "application/json", apikey: key };

    /* the older anon keys are also sent this way; the new sb_ keys are not */
    if (!key.startsWith("sb_")) {
        headers.Authorization = "Bearer " + key;
    }

    try {
        const response = await fetch(SUPABASE.url.trim().replace(/\/+$/, "") + "/auth/v1/" + path, {
            method: "POST",
            headers,
            body: JSON.stringify(body),
            cache: "no-store",
            signal: controller.signal
        });

        let data = {};

        try {
            data = await response.json() || {};
        } catch (error) {
            data = {};
        }

        return { status: response.status, data };

    } catch (error) {
        return { status: 0, data: {}, slow: error.name === "AbortError" };

    } finally {
        clearTimeout(timer);
    }
}

/* Supabase's own words about what went wrong */
function authErrorText(data) {
    return String(data.msg || data.message || data.error_description || data.error || "").trim();
}

/* The error code in a Supabase reply, or empty text */
function authErrorCode(data) {
    return String(data.error_code || "").trim();
}

/* the parts of an answer that mean the same for sending and checking */
function commonAuthAnswer(reply) {

    if (reply.status === 0) {
        return { answer: reply.slow ? "slow" : "offline" };
    }

    const text = authErrorText(reply.data);

    /* a wrong Project URL, or a key the project doesn't know ("Invalid API key") */
    if (reply.status === 404 || reply.status === 401) {
        return { answer: "setup", detail: text || "HTTP " + reply.status };
    }

    return null;
}

/*
   Emails a code to the address. Resolves to { answer, seconds, detail }:
   sent | wait (seconds until another may be sent) | busy (too many this hour)
   | refused (the address can't be used) | offline | slow | setup | error | off
*/
async function sendEmailCode(email) {

    if (!emailCodesReady()) {
        return { answer: "off" };
    }

    /* create_user: a new address is added to the project's list of addresses */
    const reply = await callSupabaseAuth("otp", { email, create_user: true });

    if (reply.status >= 200 && reply.status < 300) {
        return { answer: "sent" };
    }

    const common = commonAuthAnswer(reply);

    if (common) {
        return common;
    }

    const text = authErrorText(reply.data);
    const code = authErrorCode(reply.data);

    if (reply.status === 429 || /rate_limit/.test(code)) {

        /* "you can only request this after 54 seconds" */
        const found = text.match(/(\d+)\s*sec/i);

        return found
            ? { answer: "wait", seconds: Number(found[1]) }
            : { answer: "busy" };
    }

    if (code === "email_address_invalid" || code === "validation_failed" || /email address .* invalid/i.test(text)) {
        return { answer: "refused", detail: text };
    }

    if (reply.status >= 400 && reply.status < 500) {
        return { answer: "setup", detail: text || "HTTP " + reply.status };
    }

    return { answer: "error", detail: text || "HTTP " + reply.status };
}

/*
   Checks a typed code. Resolves to { answer, detail }:
   right | wrong (wrong or expired) | tries (too many tries) | offline | slow | setup | error | off
*/
async function checkEmailCode(email, code) {

    if (!emailCodesReady()) {
        return { answer: "off" };
    }

    /* "email" covers a new address (sign-up code) and one already known */
    const reply = await callSupabaseAuth("verify", { type: "email", email, token: code });

    if (reply.status >= 200 && reply.status < 300) {
        return { answer: "right" };
    }

    const common = commonAuthAnswer(reply);

    if (common) {
        return common;
    }

    if (reply.status === 429) {
        return { answer: "tries" };
    }

    if (reply.status >= 400 && reply.status < 500) {
        return { answer: "wrong" };
    }

    return { answer: "error", detail: authErrorText(reply.data) || "HTTP " + reply.status };
}

/* what to tell the person about an answer that isn't "sent" or "right" */
function emailCodeProblem(result) {

    const detail = result.detail ? " (" + result.detail + ")" : "";

    switch (result.answer) {

        case "offline":
            return "Couldn't reach the email service. Check your internet connection and try again.";

        case "slow":
            return "The email service took too long to answer. Try again.";

        case "wait":
            return "A code was sent a moment ago. You can ask for a new one in " +
                result.seconds + " seconds.";

        case "busy":
            return "Too many codes were sent in the last hour. Please try again later.";

        case "refused":
            return "A code can't be sent to this address. Check it, or use a different email.";

        case "wrong":
            return "That code is wrong or has expired. Check it, or press Resend code for a new one.";

        case "tries":
            return "Too many tries. Wait a minute, then try again.";

        case "setup":
            return "Email codes aren't set up correctly on this site" + detail + ".";

        case "off":
            return "Email codes aren't set up on this site yet.";

        default:
            return "Something went wrong" + detail + ". Please try again.";
    }
}

/* ==================================
   THE "CHECK YOUR EMAIL" STEP
================================== */

/* when a code was last sent to each address (this page only) */
const emailCodeSentAt = new Map();

/*
   Draws the step inside options.container and sends the code.

   options:
     container     element the step is drawn in (its content is replaced)
     email         the address
     purpose       words after "Type it here to ...", like "create your account"
     verifyLabel   "Verify & Create Account"
     backLabel     "Use a different email"
     buttonClass   class of the main button (default "calculate-btn")
     onVerified    called after the right code; may return a Promise
     onBack        called by the back link
     send, check   default sendEmailCode / checkEmailCode (tests pass pretend ones)

   Returns { stop } (stops the Resend countdown).
*/
function startEmailCodeStep(options) {

    const email = String(options.email || "").trim();
    const key = email.toLowerCase();
    const send = options.send || sendEmailCode;
    const check = options.check || checkEmailCode;

    const container = options.container;

    container.innerHTML = `
        <form class="code-step" novalidate>

            <h2 class="code-step-title">Check your email</h2>

            <p class="code-step-text"></p>

            <div class="form-group">

                <label for="emailCodeInput">Code from the email</label>

                <input
                    type="text"
                    id="emailCodeInput"
                    class="code-input"
                    inputmode="numeric"
                    autocomplete="one-time-code"
                    maxlength="12"
                    spellcheck="false"
                    placeholder="Enter the code">

                <small class="error-message email-status" aria-live="polite"></small>

            </div>

            <button type="submit" class="code-verify"></button>

            <div class="code-step-links">

                <button type="button" class="link-button code-resend">
                    Resend code
                </button>

                <button type="button" class="link-button code-back"></button>

            </div>

        </form>
    `;

    const form = container.querySelector("form");
    const text = container.querySelector(".code-step-text");
    const input = container.querySelector(".code-input");
    const message = container.querySelector(".email-status");
    const verifyButton = container.querySelector(".code-verify");
    const resendButton = container.querySelector(".code-resend");
    const backButton = container.querySelector(".code-back");

    verifyButton.className = (options.buttonClass || "calculate-btn") + " code-verify";
    verifyButton.textContent = options.verifyLabel || "Verify";
    backButton.textContent = options.backLabel || "Back";

    const purpose = options.purpose || "continue";

    let countdown = null;
    let busy = false;
    let stopped = false;

    /* ---------- messages ---------- */

    function say(type, words) {
        message.className = "error-message email-status " + type;
        message.textContent = words;
        input.classList.toggle("input-error", type === "is-error");
    }

    /* "We sent a code to <strong>email</strong>. ..." */
    function setText(before, after) {

        const strong = document.createElement("strong");
        strong.textContent = email;

        text.textContent = "";
        text.append(before, strong, after);
    }

    /* ---------- Resend countdown ---------- */

    function waitToResend(seconds) {

        clearInterval(countdown);

        let left = Math.max(1, Math.ceil(seconds));

        const show = () => {
            const s = String(left % 60).padStart(2, "0");
            resendButton.textContent = "Resend code in " + Math.floor(left / 60) + ":" + s;
        };

        resendButton.disabled = true;
        show();

        countdown = setInterval(() => {

            left--;

            if (left <= 0 || stopped) {
                clearInterval(countdown);
                resendButton.disabled = false;
                resendButton.textContent = "Resend code";
                return;
            }

            show();
        }, 1000);
    }

    /* ---------- sending ---------- */

    async function sendCode() {

        if (busy) {
            return;
        }

        busy = true;
        resendButton.disabled = true;
        verifyButton.disabled = true;

        setText("Sending a code to ", "…");
        say("is-checking", "Sending the code…");

        let result;

        try {
            result = await send(email);
        } catch (error) {
            result = { answer: "error", detail: error.message };
        }

        busy = false;
        verifyButton.disabled = false;
        resendButton.disabled = false;

        if (stopped) {
            return;
        }

        if (result.answer === "sent") {

            emailCodeSentAt.set(key, Date.now());

            setText("We sent a code to ", ". Type it here to " + purpose +
                ". It can take a minute to arrive, so check Spam too.");
            say("", "");
            waitToResend(EMAIL_CODE_RESEND_SECONDS);
            input.focus();
            return;
        }

        if (result.answer === "wait") {

            /* a code from a moment ago is still on its way, or already there */
            setText("A code was sent to ", " a moment ago. Type it here to " + purpose + ".");
            say("is-info", emailCodeProblem(result));
            waitToResend(result.seconds);
            input.focus();
            return;
        }

        setText("We couldn't send a code to ", " yet.");
        say("is-error", emailCodeProblem(result));
        resendButton.textContent = "Try again";
        resendButton.focus();
    }

    /* ---------- checking ---------- */

    input.addEventListener("input", () => {

        /* numbers only ("123 456" pasted from the email is fine) */
        const digits = input.value.replace(/\D/g, "");

        if (digits !== input.value) {
            input.value = digits;
        }

        if (message.classList.contains("is-error")) {
            say("", "");
        }
    });

    form.addEventListener("submit", async event => {

        event.preventDefault();

        if (busy) {
            return;
        }

        const code = input.value.replace(/\D/g, "");

        if (code.length < 6) {
            say("is-error", "Type the code from the email.");
            input.focus();
            return;
        }

        busy = true;
        verifyButton.disabled = true;
        say("is-checking", "Checking the code…");

        let result;

        try {
            result = await check(email, code);
        } catch (error) {
            result = { answer: "error", detail: error.message };
        }

        if (stopped) {
            busy = false;
            return;
        }

        if (result.answer === "right") {

            say("is-ok", "✓ Email confirmed.");
            stop();

            try {
                await options.onVerified();
            } finally {
                busy = false;
                verifyButton.disabled = false;
            }

            return;
        }

        busy = false;
        verifyButton.disabled = false;

        say("is-error", emailCodeProblem(result));

        if (result.answer === "wrong") {
            input.select();
        }

        input.focus();
    });

    resendButton.addEventListener("click", sendCode);

    backButton.addEventListener("click", () => {
        stop();
        options.onBack();
    });

    /* Stops the countdown so the box no longer updates */
    function stop() {
        stopped = true;
        clearInterval(countdown);
    }

    /* ---------- start ---------- */

    /* back to the form and Create Account again within the minute:
       the code already sent still works, so none is sent */
    const sentAt = emailCodeSentAt.get(key);
    const secondsAgo = sentAt ? (Date.now() - sentAt) / 1000 : Infinity;

    if (secondsAgo < EMAIL_CODE_RESEND_SECONDS) {

        setText("We sent a code to ", ". Type it here to " + purpose +
            ". It can take a minute to arrive, so check Spam too.");
        waitToResend(EMAIL_CODE_RESEND_SECONDS - secondsAgo);
        input.focus();

    } else {
        sendCode();
    }

    return { stop };
}
