/* ==================================
   JEEPSYNC OFFLINE SUPPORT (service worker)
   The first visit saves a copy of every page on the phone.
   After that:
     - with signal, pages load from the internet and the
       saved copy is refreshed;
     - with no or weak signal (no answer in 3 seconds),
       the saved copy is used.
   Records themselves are never sent anywhere: they stay
   in the phone's browser storage (see js/app.js).

   After changing any file, raise CACHE_VERSION so phones
   replace their saved copy.
================================== */

const CACHE_VERSION = "jeepsync-v28";

const APP_FILES = [
    "./",
    "index.html",
    "welcome.html",
    "login.html",
    "register.html",
    "dashboard.html",
    "fare-calculator.html",
    "trip-viewer.html",
    "expense-viewer.html",
    "report-viewer.html",
    "profile.html",
    "about.html",
    "privacy.html",
    "style.css",
    "js/app.js",
    "js/auth.js",
    "js/email-check.js",
    "js/email-code.js",
    "js/names.js",
    "js/pwa.js",
    "js/transfer.js",
    "js/tutorial.js",
    "js/google-signin.js",
    "js/facebook-signin.js",
    "manifest.webmanifest",
    "icons/logo.png",
    "icons/favicon-32.png",
    "icons/icon-192.png",
    "icons/icon-512.png",
    "icons/icon-maskable-512.png",
    "icons/apple-touch-icon.png"
];

const NETWORK_WAIT_MS = 3000;

self.addEventListener("install", event => {

    event.waitUntil(
        caches.open(CACHE_VERSION)
            .then(cache => cache.addAll(APP_FILES))
            .then(() => self.skipWaiting())
    );
});

/* remove copies saved by older versions */
self.addEventListener("activate", event => {

    event.waitUntil(
        caches.keys()
            .then(keys => Promise.all(
                keys
                    .filter(key => key.startsWith("jeepsync-") && key !== CACHE_VERSION)
                    .map(key => caches.delete(key))
            ))
            .then(() => self.clients.claim())
    );
});

/* Keeps a copy of the response for offline use */
function saveCopy(request, response) {

    if (response && response.ok) {

        const copy = response.clone();

        caches.open(CACHE_VERSION).then(cache => cache.put(request, copy));
    }

    return response;
}

/* The copy kept for this request, if any */
function savedCopy(request) {

    return caches.match(request, { ignoreSearch: true })
        .then(hit => hit || (
            request.mode === "navigate"
                ? savedPage(request)
                : undefined
        ));
}

/* some hosts shorten links ("/login" for "login.html"):
   open the saved page of that name, or the Welcome page */
function savedPage(request) {

    const path = new URL(request.url).pathname;

    const page =
        path.endsWith("/") ? "index.html" : path.split("/").pop() + ".html";

    return caches.match(page)
        .then(hit => hit || caches.match("welcome.html"));
}

/* internet first; the saved copy when offline or too slow */
function networkFirst(request) {

    return new Promise(resolve => {

        let answered = false;

        const answer = response => {
            if (!answered && response) {
                answered = true;
                resolve(response);
            }
        };

        const timer = setTimeout(() => {
            savedCopy(request).then(answer);
        }, NETWORK_WAIT_MS);

        fetch(request)
            .then(response => {
                clearTimeout(timer);
                answer(saveCopy(request, response));
            })
            .catch(() => {
                clearTimeout(timer);
                savedCopy(request).then(hit => answer(hit || Response.error()));
            });
    });
}

/* fonts never change: saved copy first */
function cacheFirst(request) {

    return caches.match(request).then(hit =>
        hit || fetch(request).then(response => saveCopy(request, response))
    );
}

self.addEventListener("fetch", event => {

    const request = event.request;

    if (request.method !== "GET") {
        return;
    }

    const url = new URL(request.url);

    if (url.origin === self.location.origin) {

        event.respondWith(networkFirst(request));

    } else if (url.hostname === "fonts.googleapis.com" ||
               url.hostname === "fonts.gstatic.com" ||
               url.hostname === "api.fontshare.com" ||
               url.hostname === "cdn.fontshare.com") {

        event.respondWith(cacheFirst(request));
    }
});
