package jeepsync.model;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * A person's name as Create Account and Edit Profile ask for it:
 * last name, first name and a middle initial (optional).
 *
 * Encapsulation: the three parts are private and cleaned once, here
 *                (extra spaces dropped, the initial in capitals, no dot).
 * Immutable    : a changed name is a new PersonName.
 *
 * The full name shown everywhere else is built from the parts:
 *   "Dela Cruz", "Juan", "D"  ->  "Juan D. Dela Cruz"
 *   "Dela Cruz", "Juan", ""   ->  "Juan Dela Cruz"
 *
 * Same rules as the website's js/names.js.
 */
public final class PersonName {

    /** Said when the middle initial is not 1 or 2 letters (same text as the website). */
    public static final String MIDDLE_INITIAL_ERROR =
            "Use 1 or 2 letters for the middle initial, like D.";

    /** Words that start a last name: Dela Cruz, De los Santos, San Juan, ... */
    private static final List<String> LAST_NAME_PARTICLES = Arrays.asList(
            "da", "de", "del", "dela", "delos", "della", "des", "di", "du",
            "la", "las", "le", "los", "san", "santa", "santo", "sta", "sto",
            "van", "von");

    private final String lastName;
    private final String firstName;
    private final String middleInitial;

    /** The name from the three boxes (the middle initial may be empty). */
    public PersonName(String lastName, String firstName, String middleInitial) {

        this.lastName = cleanPart(lastName);
        this.firstName = cleanPart(firstName);
        this.middleInitial = cleanInitial(middleInitial);
    }

    /**
     * An account saved before the name had three parts has only its full
     * name: this splits it (a best guess; Edit Profile can correct it).
     *   "Juan D. Dela Cruz" -> Dela Cruz / Juan / D
     *   "Ana Marie Reyes"   -> Reyes / Ana Marie / -
     *   "Juan Dela Cruz"    -> Dela Cruz / Juan / -
     */
    public static PersonName fromFullName(String fullName) {

        String clean = cleanPart(fullName);
        String[] words = clean.isEmpty() ? new String[0] : clean.split(" ");

        if (words.length == 0) {
            return new PersonName("", "", "");
        }

        if (words.length == 1) {
            return new PersonName("", words[0], "");
        }

        // 1 or 2 letters in the middle ("D." or "D") are the middle initial
        for (int i = 1; i < words.length - 1; i++) {

            if (words[i].matches("\\p{L}{1,2}\\.|\\p{L}")) {
                return new PersonName(
                        join(words, i + 1, words.length), join(words, 0, i), words[i]);
            }
        }

        // otherwise the last word, with any "Dela", "De los", "San" before it
        int start = words.length - 1;

        while (start > 1 && isParticle(words[start - 1])) {
            start--;
        }

        return new PersonName(join(words, start, words.length), join(words, 0, start), "");
    }

    public String getLastName() {
        return lastName;
    }

    public String getFirstName() {
        return firstName;
    }

    /** "D" (no dot), or "" when none was given. */
    public String getMiddleInitial() {
        return middleInitial;
    }

    /** True when the middle initial is empty, or 1 or 2 letters. */
    public boolean hasValidMiddleInitial() {
        return middleInitial.matches("\\p{L}{0,2}");
    }

    /** "Juan D. Dela Cruz" (without a middle initial: "Juan Dela Cruz"). */
    public String getFullName() {

        StringBuilder name = new StringBuilder(firstName);

        if (!middleInitial.isEmpty()) {
            name.append(name.length() > 0 ? " " : "").append(middleInitial).append('.');
        }

        if (!lastName.isEmpty()) {
            name.append(name.length() > 0 ? " " : "").append(lastName);
        }

        return name.toString();
    }

    /** The full name. */
    @Override
    public String toString() {
        return getFullName();
    }

    // ======================================================
    //  CLEANING
    // ======================================================

    /** "  juan   carlos " -> "juan carlos" */
    private static String cleanPart(String text) {
        return text == null ? "" : text.trim().replaceAll("\\s+", " ");
    }

    /** "d." -> "D", " dc " -> "DC" */
    private static String cleanInitial(String text) {
        return text == null ? "" : text.replaceAll("[.\\s]", "").toUpperCase(Locale.ROOT);
    }

    private static boolean isParticle(String word) {
        return LAST_NAME_PARTICLES.contains(word.toLowerCase(Locale.ROOT).replaceAll("\\.$", ""));
    }

    /** words[from] to words[to - 1], with spaces between */
    private static String join(String[] words, int from, int to) {
        return String.join(" ", Arrays.copyOfRange(words, from, to));
    }
}
