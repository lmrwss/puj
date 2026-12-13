/* ==================================
   JEEPSYNC ACCOUNTS: PASSWORDS
   Used by Sign In, Create Account and Profile.

   Passwords are never saved as typed. Each account keeps
     passwordSalt  random text made when the password is set
     passwordHash  SHA-256 of (salt + password)
   Signing in hashes what was typed the same way and compares.
   Accounts made before this kept a plain "password"; it is
   replaced by a hash the next time that account signs in.

   SHA-256 is written out here (not crypto.subtle) so it also
   works offline, from a file and on plain http.
================================== */

const SHA256_K = [
    0x428a2f98, 0x71374491, 0xb5c0fbcf, 0xe9b5dba5, 0x3956c25b, 0x59f111f1, 0x923f82a4, 0xab1c5ed5,
    0xd807aa98, 0x12835b01, 0x243185be, 0x550c7dc3, 0x72be5d74, 0x80deb1fe, 0x9bdc06a7, 0xc19bf174,
    0xe49b69c1, 0xefbe4786, 0x0fc19dc6, 0x240ca1cc, 0x2de92c6f, 0x4a7484aa, 0x5cb0a9dc, 0x76f988da,
    0x983e5152, 0xa831c66d, 0xb00327c8, 0xbf597fc7, 0xc6e00bf3, 0xd5a79147, 0x06ca6351, 0x14292967,
    0x27b70a85, 0x2e1b2138, 0x4d2c6dfc, 0x53380d13, 0x650a7354, 0x766a0abb, 0x81c2c92e, 0x92722c85,
    0xa2bfe8a1, 0xa81a664b, 0xc24b8b70, 0xc76c51a3, 0xd192e819, 0xd6990624, 0xf40e3585, 0x106aa070,
    0x19a4c116, 0x1e376c08, 0x2748774c, 0x34b0bcb5, 0x391c0cb3, 0x4ed8aa4a, 0x5b9cca4f, 0x682e6ff3,
    0x748f82ee, 0x78a5636f, 0x84c87814, 0x8cc70208, 0x90befffa, 0xa4506ceb, 0xbef9a3f7, 0xc67178f2
];

/* Bit rotation used by the SHA-256 password hash */
function rotateRight(value, bits) {

    return (value >>> bits) | (value << (32 - bits));
}

/* sha256Hex("abc") -> "ba7816bf...f20015ad" */
function sha256Hex(text) {

    const bytes = new TextEncoder().encode(String(text));

    /* message + 0x80 + zeros + 8-byte length, in 64-byte blocks */
    const length = Math.ceil((bytes.length + 9) / 64) * 64;

    const data = new Uint8Array(length);

    data.set(bytes);
    data[bytes.length] = 0x80;

    const view = new DataView(data.buffer);

    const bitLength = bytes.length * 8;

    view.setUint32(length - 8, Math.floor(bitLength / 0x100000000));
    view.setUint32(length - 4, bitLength >>> 0);

    const hash = [
        0x6a09e667, 0xbb67ae85, 0x3c6ef372, 0xa54ff53a,
        0x510e527f, 0x9b05688c, 0x1f83d9ab, 0x5be0cd19
    ];

    const w = new Uint32Array(64);

    for (let offset = 0; offset < length; offset += 64) {

        for (let i = 0; i < 16; i++) {
            w[i] = view.getUint32(offset + i * 4);
        }

        for (let i = 16; i < 64; i++) {

            const s0 = rotateRight(w[i - 15], 7) ^ rotateRight(w[i - 15], 18) ^ (w[i - 15] >>> 3);
            const s1 = rotateRight(w[i - 2], 17) ^ rotateRight(w[i - 2], 19) ^ (w[i - 2] >>> 10);

            w[i] = (w[i - 16] + s0 + w[i - 7] + s1) >>> 0;
        }

        let [a, b, c, d, e, f, g, h] = hash;

        for (let i = 0; i < 64; i++) {

            const s1 = rotateRight(e, 6) ^ rotateRight(e, 11) ^ rotateRight(e, 25);
            const choose = (e & f) ^ (~e & g);
            const temp1 = (h + s1 + choose + SHA256_K[i] + w[i]) >>> 0;

            const s0 = rotateRight(a, 2) ^ rotateRight(a, 13) ^ rotateRight(a, 22);
            const majority = (a & b) ^ (a & c) ^ (b & c);
            const temp2 = (s0 + majority) >>> 0;

            h = g;
            g = f;
            f = e;
            e = (d + temp1) >>> 0;
            d = c;
            c = b;
            b = a;
            a = (temp1 + temp2) >>> 0;
        }

        [a, b, c, d, e, f, g, h].forEach((value, i) => {
            hash[i] = (hash[i] + value) >>> 0;
        });
    }

    return hash.map(value => value.toString(16).padStart(8, "0")).join("");
}

/* 16 random bytes as hex */
function makePasswordSalt() {

    const bytes = new Uint8Array(16);

    if (window.crypto && crypto.getRandomValues) {
        crypto.getRandomValues(bytes);
    } else {
        bytes.forEach((_, i) => { bytes[i] = Math.floor(Math.random() * 256); });
    }

    return [...bytes].map(byte => byte.toString(16).padStart(2, "0")).join("");
}

/* sets (or changes) an account's password */
function setUserPassword(user, password) {

    user.passwordSalt = makePasswordSalt();
    user.passwordHash = sha256Hex(user.passwordSalt + password);

    delete user.password;
}

/* True when the typed password matches the account's saved hash */
function passwordMatches(user, password) {

    if (user.passwordHash) {
        return sha256Hex((user.passwordSalt || "") + password) === user.passwordHash;
    }

    /* account from before passwords were hashed */
    return typeof user.password === "string" && user.password === password;
}

/* false for an account made with "Continue with Google"
   that has not set a JeepSync password yet */
function accountHasPassword(user) {

    return !!user.passwordHash || typeof user.password === "string";
}

/* true when the account still has a plain password to replace */
function hasPlainPassword(user) {

    return typeof user.password === "string" && !user.passwordHash;
}

/* ==================================
   SHOW / HIDE PASSWORD
   <div class="password-field">
       <input type="password" id="password">
       <button type="button" class="toggle-password"
               data-target="password">Show</button>
   </div>
================================== */

function setupPasswordToggles() {

    document
        .querySelectorAll(".toggle-password:not([data-ready])")
        .forEach(button => {

            button.dataset.ready = "true";

            button.addEventListener("click", () => {

                const input =
                    document.getElementById(button.dataset.target);

                const show = input.type === "password";

                input.type = show ? "text" : "password";

                button.textContent = show ? "Hide" : "Show";

                button.setAttribute("aria-pressed", String(show));

                button.setAttribute("aria-label", (show ? "Hide" : "Show") + " password");

                /* keep typing where you left off */
                input.focus();
            });
        });
}

setupPasswordToggles();
