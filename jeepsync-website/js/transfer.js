/* ==================================
   JEEPSYNC: MOVING RECORDS BETWEEN PHONES
   Every phone keeps its own records (see js/app.js) and
   there is no server, so records travel as a small file
   (sent by Bluetooth, Messenger, email or USB cable):

   DRIVER "Save Records File" -> account, chosen owner, trips,
          expenses and saved reports
   OWNER  "Open Driver File"  -> that driver's jeepney shows in the
          owner's Report Viewer. A newer file from the same
          driver replaces their trips and expenses; saved
          reports are added (same day = replaced).
   OWNER  "Save Owner File"   -> the owner's name and boundary fee
   DRIVER "Open Owner File"   -> that owner becomes the driver's
          owner, with their boundary fee
   DRIVER opening their OWN records file restores it (new phone).

   Accounts added from a file carry no password, so nobody can
   sign in to them on that phone. Every field read from a file
   is checked and cleaned before it is saved.
   Needs js/app.js (current user, record storage).
================================== */

const TRANSFER_APP = "JeepSync";

const TRANSFER_VERSION = 1;

const TRANSFER_KIND = {
    driver: "driver-records",
    owner: "owner-card"
};

/* drivers an owner opened from a file:
   { driverUsername: { owner, name, exportedAt, importedAt, trips, expenses, reports } } */
const TRANSFER_LOG_KEY = DATA_PREFIX + "transfers";

const TRANSFER_MAX_BYTES = 5 * 1024 * 1024;

const TRANSFER_PASSENGER_TYPES = ["Regular", "Student", "Senior Citizen", "PWD"];

/* ==================================
   SMALL HELPERS
================================== */

function readJson(key, fallback) {

    try {
        const value = JSON.parse(localStorage.getItem(key));
        return value == null ? fallback : value;
    } catch (error) {
        return fallback;
    }
}

/* Saves a value in localStorage as JSON */
function writeJson(key, value) {

    localStorage.setItem(key, JSON.stringify(value));
}

/* True when two usernames are the same, ignoring capitals */
function sameUsername(a, b) {

    return String(a).toLowerCase() === String(b).toLowerCase();
}

/* An amount in pesos, e.g. ₱1,250.00 */
function transferPeso(amount) {

    return "₱" + Number(amount).toLocaleString("en-US", {
        minimumFractionDigits: 2,
        maximumFractionDigits: 2
    });
}

/* "November 19, 2026, 3:20 PM" */
function transferTime(iso) {

    if (!iso) {
        return "an unknown time";
    }

    return new Date(iso).toLocaleString("en-US", {
        month: "long",
        day: "numeric",
        year: "numeric",
        hour: "numeric",
        minute: "2-digit"
    });
}

/* A count with its word, e.g. "1 trip" or "3 trips" */
function countLabel(count, word) {

    return count + " " + word + (count === 1 ? "" : "s");
}

/* ==================================
   CLEANING WHAT A FILE CONTAINS
================================== */

function cleanText(value, max) {

    return value == null ? "" : String(value).trim().slice(0, max);
}

/* A number rounded to centavos (0 if it is not a number) */
function cleanAmount(value) {

    const number = Number(value);

    return Number.isFinite(number) ? Math.round(number * 100) / 100 : 0;
}

/* The date-time text if it is valid, otherwise empty */
function cleanTimestamp(value) {

    const text = cleanText(value, 40);

    return text && !isNaN(Date.parse(text)) ? text : "";
}

/* A checked copy of an account read from a file (null if broken) */
function cleanAccount(account, role) {

    if (!account || typeof account !== "object") {
        return null;
    }

    const username = cleanText(account.username, 40);

    if (!username || sameUsername(username, "guest")) {
        return null;
    }

    return {
        username,
        fullname: cleanText(account.fullname, 80) || username,
        role
    };
}

/* A checked copy of a trip read from a file (null if broken) */
function cleanTrip(trip) {

    if (!trip || typeof trip !== "object") {
        return null;
    }

    const origin = cleanText(trip.origin, 60);
    const destination = cleanText(trip.destination, 60);

    if (!origin || !destination) {
        return null;
    }

    const clean = {
        id: cleanText(trip.id, 40) || makeRecordId(),
        recordedAt: cleanTimestamp(trip.recordedAt),
        origin,
        destination,
        passengerType:
            TRANSFER_PASSENGER_TYPES.includes(trip.passengerType)
            ? trip.passengerType
            : "Regular",
        fare: Math.max(0, cleanAmount(trip.fare))
    };

    if (trip.regularFare != null) {
        clean.regularFare = Math.max(0, cleanAmount(trip.regularFare));
    }

    return clean;
}

/* A checked copy of an expense read from a file (null if broken) */
function cleanExpense(expense) {

    if (!expense || typeof expense !== "object") {
        return null;
    }

    const description = cleanText(expense.description, 80);

    if (!description) {
        return null;
    }

    return {
        id: cleanText(expense.id, 40) || makeRecordId(),
        referenceNo: cleanText(expense.referenceNo, 20),
        date: cleanText(expense.date, 40),
        recordedAt: cleanTimestamp(expense.recordedAt),
        description,
        paymentMethod:
            PAYMENT_METHODS.includes(expense.paymentMethod)
            ? expense.paymentMethod
            : PAYMENT_METHODS[0],
        amount: Math.max(0, cleanAmount(expense.amount)),
        status: "Recorded"
    };
}

/* a saved daily report; only its totals are kept
   (the Report Viewer shows saved reports as a summary) */
function cleanReport(report, driver) {

    if (!report || typeof report !== "object") {
        return null;
    }

    const date = cleanText(report.date, 10);

    if (!/^\d{4}-\d{2}-\d{2}$/.test(date)) {
        return null;
    }

    const id = Math.floor(Number(report.id));

    const passengers = Math.max(0, Math.floor(cleanAmount(report.passengers)));
    const collection = cleanAmount(report.collection);
    const expenses = cleanAmount(report.expenses);
    const boundary = cleanAmount(report.boundary);
    const income = cleanAmount(report.income);
    const status = income >= 0 ? "SETTLED" : "UNSETTLED";

    const ownerUsername = cleanText(report.ownerUsername, 40);
    const ownerName = cleanText(report.ownerName, 80);

    return {
        id: id > 0 ? id : Date.now(),
        date,
        driverUsername: driver.username,
        driverName: driver.fullname,
        ownerUsername,
        ownerName,
        passengers,
        collection,
        expenses,
        boundary,
        income,
        status,
        text: cleanText(report.text, 20000),
        data: {
            date,
            preparedBy: driver.fullname,
            role: "Driver",
            ownerUsername,
            ownerName,
            passengers,
            collection,
            expenses,
            net: collection - expenses,
            boundary,
            income,
            shortBy: income < 0 ? -income : 0,
            status
        }
    };
}

/* ==================================
   SAVING A FILE
================================== */

function buildDriverFile() {

    const me = getUsername();

    const users = readJson("users", []);

    const choice = readJson("driverOwners", {})[me];

    const owner =
        choice && choice.owner
        ? users.find(user =>
            user.username === choice.owner &&
            String(user.role || "").toLowerCase() === "owner")
        : null;

    return {
        app: TRANSFER_APP,
        version: TRANSFER_VERSION,
        kind: TRANSFER_KIND.driver,
        exportedAt: new Date().toISOString(),
        account: { username: me, fullname: getDisplayName(), role: "driver" },
        owner: owner ? { username: owner.username, name: owner.fullname || owner.username } : null,
        trips: getTrips(),
        expenses: getExpenses(),
        reports: readJson("dailyReports", []).filter(report => report.driverUsername === me)
    };
}

/* The file an owner gives to drivers: the owner's account and boundary fee */
function buildOwnerFile(boundaryFee) {

    return {
        app: TRANSFER_APP,
        version: TRANSFER_VERSION,
        kind: TRANSFER_KIND.owner,
        exportedAt: new Date().toISOString(),
        account: { username: getUsername(), fullname: getDisplayName(), role: "owner" },
        boundaryFee: cleanAmount(boundaryFee)
    };
}

/* JeepSync-driver-juan-2026-11-19.json */
function transferFileName(data) {

    const who =
        String(data.account.username).replace(/[^\w-]+/g, "_");

    const day =
        data.exportedAt.slice(0, 10);

    return "JeepSync-" +
        (data.kind === TRANSFER_KIND.owner ? "owner" : "driver") +
        "-" + who + "-" + day + ".json";
}

/* opens the phone's share sheet when it can share files,
   otherwise saves to Downloads.
   Resolves to { status: "shared" | "downloaded" | "cancelled", fileName } */
async function deliverTransferFile(data) {

    const fileName = transferFileName(data);

    const text = JSON.stringify(data, null, 2);

    const file =
        new File([text], fileName, { type: "application/json" });

    if (navigator.canShare && navigator.canShare({ files: [file] })) {

        try {

            await navigator.share({ files: [file], title: fileName });

            return { status: "shared", fileName };

        } catch (error) {

            if (error && error.name === "AbortError") {
                return { status: "cancelled", fileName };
            }
            /* sharing failed: save it instead */
        }
    }

    const url = URL.createObjectURL(file);

    const link = document.createElement("a");

    link.href = url;
    link.download = fileName;

    document.body.appendChild(link);
    link.click();
    link.remove();

    setTimeout(() => URL.revokeObjectURL(url), 1000);

    return { status: "downloaded", fileName };
}

/* ==================================
   OPENING A FILE
================================== */

/* resolves to { data } (checked and cleaned) or { error } */
async function readTransferFile(file) {

    if (!file) {
        return { error: "No file was chosen." };
    }

    if (file.size > TRANSFER_MAX_BYTES) {
        return { error: "This file is too big to be a JeepSync file." };
    }

    let raw;

    try {
        raw = JSON.parse(await file.text());
    } catch (error) {
        return { error: "This isn't a JeepSync file. Choose the .json file JeepSync saved." };
    }

    if (!raw || raw.app !== TRANSFER_APP || typeof raw.version !== "number") {
        return { error: "This isn't a JeepSync file. Choose the .json file JeepSync saved." };
    }

    if (raw.version > TRANSFER_VERSION) {
        return { error: "This file comes from a newer JeepSync. Open the app with internet once to update it, then try again." };
    }

    const exportedAt = cleanTimestamp(raw.exportedAt);

    if (raw.kind === TRANSFER_KIND.driver) {

        const account = cleanAccount(raw.account, "driver");

        if (!account) {
            return { error: "This file has no driver account in it." };
        }

        const list = value => Array.isArray(value) ? value : [];

        const trips = list(raw.trips).map(cleanTrip).filter(Boolean);

        const expenses = list(raw.expenses).map(cleanExpense).filter(Boolean);

        normalizeExpenses(expenses);

        const reports =
            list(raw.reports)
                .map(report => cleanReport(report, account))
                .filter(Boolean);

        const owner =
            raw.owner && typeof raw.owner === "object"
            ? cleanAccount({ username: raw.owner.username, fullname: raw.owner.name }, "owner")
            : null;

        return {
            data: { kind: raw.kind, exportedAt, account, owner, trips, expenses, reports }
        };
    }

    if (raw.kind === TRANSFER_KIND.owner) {

        const account = cleanAccount(raw.account, "owner");

        const fee = Number(raw.boundaryFee);

        if (!account) {
            return { error: "This file has no owner account in it." };
        }

        if (!Number.isFinite(fee) || fee < 0) {
            return { error: "This owner file has no valid boundary fee." };
        }

        return {
            data: { kind: raw.kind, exportedAt, account, boundaryFee: cleanAmount(fee) }
        };
    }

    return { error: "This JeepSync file can't be opened here." };
}

/* what opening the file would do on this phone:
   { error } or { title, message, confirmLabel, apply() -> toast text } */
function planTransferImport(data) {

    const role = getRoleKey();

    const me = getUsername();

    const myName = getDisplayName();

    const users = readJson("users", []);

    const local =
        users.find(user => sameUsername(user.username, data.account.username));

    const localRole =
        local ? String(local.role || "").toLowerCase() : "";

    const who =
        data.account.fullname + " (@" + data.account.username + ")";

    /* OWNER opens a DRIVER's file */

    if (role === "owner" && data.kind === TRANSFER_KIND.driver) {

        if (sameUsername(data.account.username, me)) {
            return { error: "This file is from your own account." };
        }

        if (local && localRole !== "driver") {
            return {
                error: "A " + (localRole || "different") + " account named @" + local.username +
                       " is already on this phone, so this driver file can't be added."
            };
        }

        const driverUsername = local ? local.username : data.account.username;

        const choice = readJson("driverOwners", {})[driverUsername];

        const previous = readJson(TRANSFER_LOG_KEY, {})[driverUsername];

        const notes = [];

        if (choice && choice.owner && choice.owner !== me) {
            notes.push("On this phone they are listed under another owner. Opening the file moves them to you.");
        }

        if (data.owner && !sameUsername(data.owner.username, me)) {
            notes.push("On their phone they chose " + data.owner.fullname + " as their owner.");
        }

        if (previous && previous.exportedAt && data.exportedAt &&
            Date.parse(data.exportedAt) < Date.parse(previous.exportedAt)) {
            notes.push("This file is OLDER than the one you opened before (" +
                       transferTime(previous.exportedAt) + ").");
        }

        if (local) {
            notes.push("Their trips and expenses on this phone are replaced by the ones in the file.");
        }

        return {
            title: local ? "Update this driver's records?" : "Add this driver's jeepney?",
            message:
                who + "\n" +
                countLabel(data.trips.length, "trip") + " · " +
                countLabel(data.expenses.length, "expense") + " · " +
                countLabel(data.reports.length, "saved report") + "\n" +
                "File saved " + transferTime(data.exportedAt) + "." +
                (notes.length ? "\n\n" + notes.join("\n") : ""),
            confirmLabel: local ? "Update Records" : "Add Driver",
            apply: () => applyDriverFileForOwner(data, driverUsername, me, myName)
        };
    }

    /* DRIVER opens an OWNER's file */

    if (role === "driver" && data.kind === TRANSFER_KIND.owner) {

        if (sameUsername(data.account.username, me)) {
            return { error: "This owner file has the same username as your account." };
        }

        if (local && localRole !== "owner") {
            return {
                error: "A " + (localRole || "different") + " account named @" + local.username +
                       " is already on this phone, so this owner can't be added."
            };
        }

        const ownerUsername = local ? local.username : data.account.username;

        const choice = readJson("driverOwners", {})[me];

        const current =
            choice && choice.owner && choice.owner !== ownerUsername
            ? users.find(user => user.username === choice.owner)
            : null;

        return {
            title: "Set your jeepney owner?",
            message:
                who + "\n" +
                "Boundary fee: " + transferPeso(data.boundaryFee) + " a day.\n" +
                "File saved " + transferTime(data.exportedAt) + "." +
                (current
                    ? "\n\nThis replaces your current owner, " + (current.fullname || current.username) + "."
                    : choice && choice.owner === "other"
                        ? "\n\nThis replaces the fee you typed for \"Other owner\"."
                        : ""),
            confirmLabel: "Set as My Owner",
            apply: () => applyOwnerFileForDriver(data, ownerUsername, me)
        };
    }

    /* DRIVER opens their OWN records file: restore */

    if (role === "driver" && data.kind === TRANSFER_KIND.driver &&
        sameUsername(data.account.username, me)) {

        return {
            title: "Restore your records?",
            message:
                countLabel(data.trips.length, "trip") + " · " +
                countLabel(data.expenses.length, "expense") + " · " +
                countLabel(data.reports.length, "saved report") + "\n" +
                "File saved " + transferTime(data.exportedAt) + ".\n\n" +
                "The trips and expenses on this phone are replaced by the ones in the file.",
            confirmLabel: "Restore Records",
            danger: true,
            apply: () => applyOwnBackup(data, me)
        };
    }

    if (data.kind === TRANSFER_KIND.driver) {
        return { error: "This is a driver's records file. Their owner opens it in the owner's Report Viewer." };
    }

    return { error: "This is an owner file. Drivers open it in their Report Viewer to choose that owner." };
}

/* ==================================
   APPLYING A FILE
================================== */

/* adds the file's saved reports; a report for a day that is
   already there replaces it. edit(report) can change or skip
   (return null) each one. */
function mergeSavedReports(reports, driverUsername, edit) {

    const all = readJson("dailyReports", []);

    const ids = new Set(all.map(report => report.id));

    let added = 0;

    reports.forEach(original => {

        const report =
            edit({ ...original, driverUsername, data: { ...original.data } });

        if (!report) {
            return;
        }

        const sameDay =
            all.findIndex(item =>
                item.driverUsername === driverUsername && item.date === report.date
            );

        if (sameDay !== -1) {

            report.id = all[sameDay].id;

            all[sameDay] = report;

        } else {

            while (ids.has(report.id)) {
                report.id += 1;
            }

            ids.add(report.id);

            all.push(report);
        }

        added++;
    });

    writeJson("dailyReports", all);

    return added;
}

/* Saves an account's trips and expenses */
function writeRecordsOf(accountUsername, trips, expenses) {

    localStorage.setItem(DATA_PREFIX + accountUsername + ":trips", JSON.stringify(trips));

    localStorage.setItem(DATA_PREFIX + accountUsername + ":expenses", JSON.stringify(expenses));
}

/* Adds a driver's file (account and records) to the owner's data */
function applyDriverFileForOwner(data, driverUsername, me, myName) {

    /* the driver as an account that can't sign in here */
    const users = readJson("users", []);

    const local = users.find(user => user.username === driverUsername);

    if (local) {
        local.fullname = data.account.fullname;
    } else {
        users.push({
            fullname: data.account.fullname,
            username: driverUsername,
            role: "driver",
            addedFromFile: true,
            createdAt: new Date().toLocaleDateString()
        });
    }

    writeJson("users", users);

    /* this driver now drives for me */
    const choices = readJson("driverOwners", {});

    choices[driverUsername] = { owner: me };

    writeJson("driverOwners", choices);

    writeRecordsOf(driverUsername, data.trips, data.expenses);

    /* reports made out to me, or to an owner not in JeepSync */
    const reports =
        mergeSavedReports(data.reports, driverUsername, report => {

            if (report.ownerUsername && !sameUsername(report.ownerUsername, me)) {
                return null;
            }

            report.driverName = data.account.fullname;
            report.ownerUsername = me;
            report.ownerName = myName;
            report.data.ownerUsername = me;
            report.data.ownerName = myName;

            return report;
        });

    const log = readJson(TRANSFER_LOG_KEY, {});

    log[driverUsername] = {
        owner: me,
        name: data.account.fullname,
        exportedAt: data.exportedAt,
        importedAt: new Date().toISOString(),
        trips: data.trips.length,
        expenses: data.expenses.length,
        reports
    };

    writeJson(TRANSFER_LOG_KEY, log);

    return (local ? "Updated " : "Added ") + data.account.fullname + "'s jeepney: " +
        countLabel(data.trips.length, "trip") + ", " +
        countLabel(data.expenses.length, "expense") + ", " +
        countLabel(reports, "saved report") + ".";
}

/* Links the driver to the owner from the owner's file */
function applyOwnerFileForDriver(data, ownerUsername, me) {

    const users = readJson("users", []);

    const local = users.find(user => user.username === ownerUsername);

    if (local) {
        local.fullname = data.account.fullname;
    } else {
        users.push({
            fullname: data.account.fullname,
            username: ownerUsername,
            role: "owner",
            addedFromFile: true,
            createdAt: new Date().toLocaleDateString()
        });
    }

    writeJson("users", users);

    const fees = readJson("ownerBoundaryFees", {});

    fees[ownerUsername] = data.boundaryFee;

    writeJson("ownerBoundaryFees", fees);

    const choices = readJson("driverOwners", {});

    choices[me] = { owner: ownerUsername };

    writeJson("driverOwners", choices);

    return data.account.fullname + " is now your jeepney owner. Boundary fee: " +
        transferPeso(data.boundaryFee) + ".";
}

/* Restores the account's own records from its backup file */
function applyOwnBackup(data, me) {

    writeRecordsOf(me, data.trips, data.expenses);

    const reports =
        mergeSavedReports(data.reports, me, report => report);

    return "Restored " + countLabel(data.trips.length, "trip") + ", " +
        countLabel(data.expenses.length, "expense") + " and " +
        countLabel(reports, "saved report") + ".";
}

/* ==================================
   OWNER: DRIVERS ADDED FROM FILES
================================== */

function getImportedDrivers(ownerUsername) {

    const log = readJson(TRANSFER_LOG_KEY, {});

    return Object.keys(log)
        .filter(driverUsername => log[driverUsername].owner === ownerUsername)
        .map(driverUsername => ({ username: driverUsername, ...log[driverUsername] }))
        .sort((a, b) => String(a.name).localeCompare(String(b.name)));
}

/* stops showing the driver's jeepney. Their copy on this phone is
   deleted if it came from a file; saved reports are kept. */
function removeImportedDriver(driverUsername, ownerUsername) {

    const choices = readJson("driverOwners", {});

    if (choices[driverUsername] && choices[driverUsername].owner === ownerUsername) {
        delete choices[driverUsername];
        writeJson("driverOwners", choices);
    }

    const users = readJson("users", []);

    const local = users.find(user => user.username === driverUsername);

    if (local && local.addedFromFile) {

        writeJson("users", users.filter(user => user !== local));

        localStorage.removeItem(DATA_PREFIX + driverUsername + ":trips");
        localStorage.removeItem(DATA_PREFIX + driverUsername + ":expenses");
    }

    const log = readJson(TRANSFER_LOG_KEY, {});

    delete log[driverUsername];

    writeJson(TRANSFER_LOG_KEY, log);
}
