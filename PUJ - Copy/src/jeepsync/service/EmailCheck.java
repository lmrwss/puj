package jeepsync.service;

import java.util.Arrays;
import java.util.List;

/**
 * What the email typed on Create Account is (the same checks as the
 * website's js/email-check.js): a misspelled provider ("juan@gmial.com"),
 * not shaped like an email, already used by an account, or a Gmail address
 * that breaks Gmail's rules. That the address is really the person's own is
 * checked afterwards with a code sent to it ({@link EmailCode}).
 */
public final class EmailCheck {

    /** Possible results of checking an email address. */
    public enum Status {
        EMPTY,
        TYPO,          // getDetail(): the address with the provider spelled right
        INVALID,
        TAKEN,
        GMAIL_RULES,   // getDetail(): the Gmail rule it breaks
        GMAIL,         // a Gmail address that follows Gmail's rules
        OK
    }

    private static final String EMAIL_SHAPE = "^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$";

    private static final List<String> GMAIL_DOMAINS = Arrays.asList("gmail.com", "googlemail.com");

    /** Real providers, never called misspellings. */
    private static final List<String> KNOWN_DOMAINS = Arrays.asList(
            "gmail.com", "googlemail.com",
            "yahoo.com", "yahoo.com.ph", "ymail.com", "rocketmail.com",
            "outlook.com", "outlook.ph", "hotmail.com", "live.com", "msn.com",
            "icloud.com", "me.com", "mac.com",
            "mail.com", "email.com", "gmx.com", "aol.com",
            "proton.me", "protonmail.com", "zoho.com", "yandex.com");

    /** Misspellings of these are pointed out. */
    private static final List<String> POPULAR_DOMAINS = Arrays.asList(
            "gmail.com", "yahoo.com", "outlook.com", "hotmail.com", "icloud.com");

    private final Status status;
    private final String detail;

    /** Holds one check result. */
    private EmailCheck(Status status, String detail) {
        this.status = status;
        this.detail = detail;
    }

    /** The result of the check. */
    public Status getStatus() {
        return status;
    }

    /** The corrected address (TYPO) or the Gmail rule broken (GMAIL_RULES); "" otherwise. */
    public String getDetail() {
        return detail;
    }

    /** Checks the typed email against the rules and the saved accounts. */
    public static EmailCheck of(String text, UserManager users) {

        String email = text == null ? "" : text.trim();

        if (email.isEmpty()) {
            return new EmailCheck(Status.EMPTY, "");
        }

        int at = email.lastIndexOf('@');
        String name = at > 0 ? email.substring(0, at) : "";
        String domain = at > 0 ? email.substring(at + 1).toLowerCase() : "";

        if (!name.isEmpty() && !domain.isEmpty() && !domain.matches(".*[\\s@].*")) {

            String better = suggestDomain(domain);

            if (!better.isEmpty()) {
                return new EmailCheck(Status.TYPO, name + "@" + better);
            }
        }

        if (!email.matches(EMAIL_SHAPE)) {
            return new EmailCheck(Status.INVALID, "");
        }

        if (users != null && users.findUserByEmail(email) != null) {
            return new EmailCheck(Status.TAKEN, "");
        }

        if (GMAIL_DOMAINS.contains(domain)) {

            String problem = gmailProblem(name);

            return problem.isEmpty()
                    ? new EmailCheck(Status.GMAIL, "")
                    : new EmailCheck(Status.GMAIL_RULES, problem);
        }

        return new EmailCheck(Status.OK, "");
    }

    /** "gmial.com" gives "gmail.com"; "" when the domain looks fine. */
    public static String suggestDomain(String domain) {

        if (KNOWN_DOMAINS.contains(domain)) {
            return "";
        }

        // gmail.co, gmail.com.ph, gmail (no ending)
        if (domain.contains("gmail")) {
            return "gmail.com";
        }

        if (POPULAR_DOMAINS.contains(domain + ".com")) {
            return domain + ".com";
        }

        String best = "";
        int bestDistance = 3;   // at most 2 typing mistakes

        for (String known : POPULAR_DOMAINS) {

            int distance = editDistance(domain, known);

            if (distance < bestDistance) {
                best = known;
                bestDistance = distance;
            }
        }

        return best;
    }

    /** Gmail's own rules for the part before the @; "" when it follows them. */
    public static String gmailProblem(String name) {

        if (!name.matches("[A-Za-z0-9.]+")) {
            return "A Gmail address only has letters, numbers and periods (.) before the @.";
        }

        if (name.startsWith(".") || name.endsWith(".") || name.contains("..")) {
            return "A Gmail address can't start or end with a period, or have two periods in a row.";
        }

        if (name.length() < 6) {
            return "A Gmail address has at least 6 characters before the @.";
        }

        if (name.replace(".", "").length() > 30) {
            return "A Gmail address has at most 30 characters before the @.";
        }

        return "";
    }

    /** Letters to add, remove, change or swap to turn a into b. */
    static int editDistance(String a, String b) {

        int[][] rows = new int[a.length() + 1][b.length() + 1];

        for (int i = 0; i <= a.length(); i++) {

            for (int j = 0; j <= b.length(); j++) {

                if (i == 0 || j == 0) {
                    rows[i][j] = i + j;
                    continue;
                }

                int change = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;

                int best = Math.min(Math.min(rows[i - 1][j] + 1, rows[i][j - 1] + 1),
                        rows[i - 1][j - 1] + change);

                if (i > 1 && j > 1 && a.charAt(i - 1) == b.charAt(j - 2) && a.charAt(i - 2) == b.charAt(j - 1)) {
                    best = Math.min(best, rows[i - 2][j - 2] + 1);
                }

                rows[i][j] = best;
            }
        }

        return rows[a.length()][b.length()];
    }
}
