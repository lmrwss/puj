/* ==========================================================
   NAMES: last name, first name and middle initial (optional)

   Create Account and Edit Profile ask for the three parts.
   Each account keeps them (lastName, firstName, middleInitial)
   and also its full name ("fullname"), built from them, which
   the rest of the website shows:
     "Dela Cruz", "Juan", "D"  ->  "Juan D. Dela Cruz"
     "Dela Cruz", "Juan", ""   ->  "Juan Dela Cruz"

   Accounts made before this have only a full name: it is split
   when the form is filled in (Edit Profile can correct it).
   Same rules as the Java app's PersonName.
========================================================== */

const MIDDLE_INITIAL_ERROR =
    "Use 1 or 2 letters for the middle initial, like D.";

/* "  juan   carlos " -> "juan carlos" */
function cleanNamePart(text) {

    return String(text || "").trim().replace(/\s+/g, " ");
}

/* "d." -> "D", " dc " -> "DC" */
function cleanMiddleInitial(text) {

    return String(text || "").replace(/[.\s]/g, "").toUpperCase();
}

/* empty, or 1 or 2 letters */
function isValidMiddleInitial(text) {

    return /^\p{L}{0,2}$/u.test(cleanMiddleInitial(text));
}

/* { lastName, firstName, middleInitial } -> "Juan D. Dela Cruz" */
function buildFullName(parts) {

    const first = cleanNamePart(parts.firstName);
    const initial = cleanMiddleInitial(parts.middleInitial);
    const last = cleanNamePart(parts.lastName);

    return [first, initial ? initial + "." : "", last]
        .filter(Boolean)
        .join(" ");
}

/* Words that start a last name: Dela Cruz, De los Santos, San Juan, ... */
const LAST_NAME_PARTICLES = [
    "da", "de", "del", "dela", "delos", "della", "des", "di", "du",
    "la", "las", "le", "los", "san", "santa", "santo", "sta", "sto",
    "van", "von"
];

/*
   A full name split into its parts (a best guess):
     "Juan D. Dela Cruz" -> Dela Cruz / Juan / D
     "Ana Marie Reyes"   -> Reyes / Ana Marie / -
     "Juan Dela Cruz"    -> Dela Cruz / Juan / -
*/
function splitFullName(fullname) {

    const clean = cleanNamePart(fullname);
    const words = clean === "" ? [] : clean.split(" ");

    if (words.length === 0) {
        return { lastName: "", firstName: "", middleInitial: "" };
    }

    if (words.length === 1) {
        return { lastName: "", firstName: words[0], middleInitial: "" };
    }

    /* 1 or 2 letters in the middle ("D." or "D") are the middle initial */
    for (let i = 1; i < words.length - 1; i++) {

        if (/^(\p{L}{1,2}\.|\p{L})$/u.test(words[i])) {

            return {
                lastName: words.slice(i + 1).join(" "),
                firstName: words.slice(0, i).join(" "),
                middleInitial: cleanMiddleInitial(words[i])
            };
        }
    }

    /* otherwise the last word, with any "Dela", "De los", "San" before it */
    let start = words.length - 1;

    while (start > 1 &&
           LAST_NAME_PARTICLES.includes(words[start - 1].toLowerCase().replace(/\.$/, ""))) {
        start--;
    }

    return {
        lastName: words.slice(start).join(" "),
        firstName: words.slice(0, start).join(" "),
        middleInitial: ""
    };
}

/*
   An account's name parts. The saved ones are used while they still
   make its full name (it may have been changed without them, e.g. by
   an older page); otherwise the full name is split.
*/
function nameParts(user) {

    const saved = {
        lastName: cleanNamePart(user && user.lastName),
        firstName: cleanNamePart(user && user.firstName),
        middleInitial: cleanMiddleInitial(user && user.middleInitial)
    };

    const fullname = cleanNamePart(user && user.fullname);

    if ((saved.lastName || saved.firstName) && buildFullName(saved) === fullname) {
        return saved;
    }

    return splitFullName(fullname);
}

/* Saves the parts in the account, and the full name built from them */
function setNameParts(user, parts) {

    user.lastName = cleanNamePart(parts.lastName);
    user.firstName = cleanNamePart(parts.firstName);
    user.middleInitial = cleanMiddleInitial(parts.middleInitial);
    user.fullname = buildFullName(user);

    return user;
}

/*
   What is wrong with the name in the three boxes, or null when nothing is:
   { field: "lastName" | "firstName" | "middleInitial", message }.
   Same order and messages as the Java app.
*/
function checkNameParts(parts) {

    if (cleanNamePart(parts.lastName) === "") {
        return { field: "lastName", message: "Please enter your last name." };
    }

    if (cleanNamePart(parts.firstName) === "") {
        return { field: "firstName", message: "Please enter your first name." };
    }

    if (!isValidMiddleInitial(parts.middleInitial)) {
        return { field: "middleInitial", message: MIDDLE_INITIAL_ERROR };
    }

    return null;
}
