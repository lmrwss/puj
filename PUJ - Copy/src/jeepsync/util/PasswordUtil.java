package jeepsync.util;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

import jeepsync.exception.InvalidInputException;

/**
 * Password rules (same as the website's Create Account page)
 * and password hashing, so passwords are never saved as plain text.
 */
public final class PasswordUtil {

    /** Shown under the password field; checkRules() answers each one in order. */
    public static final String[] RULES = {
            "At least 8 characters",
            "Uppercase letter",
            "Lowercase letter",
            "Number",
            "Special character (@$!%*?&)"
    };

    /** No objects: only static methods. */
    private PasswordUtil() {
        // only static helpers
    }

    /** One true/false per rule in RULES. */
    public static boolean[] checkRules(String password) {

        String p = password == null ? "" : password;

        return new boolean[] {
                p.length() >= 8,
                p.matches(".*[A-Z].*"),
                p.matches(".*[a-z].*"),
                p.matches(".*\\d.*"),
                p.matches(".*[@$!%*?&].*")
        };
    }

    /** Checks the password meets every rule. */
    public static void validate(String password) throws InvalidInputException {

        for (boolean passed : checkRules(password)) {

            if (!passed) {
                throw new InvalidInputException(
                        "Password needs at least 8 characters, an uppercase letter, "
                        + "a lowercase letter, a number and a special character (@$!%*?&).");
            }
        }
    }

    /** SHA-256 hash of the password, as 64 hexadecimal characters. */
    public static String hash(String password) {

        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");

            byte[] bytes = digest.digest(
                    (password == null ? "" : password).getBytes(StandardCharsets.UTF_8));

            StringBuilder hex = new StringBuilder();

            for (byte b : bytes) {
                hex.append(String.format("%02x", b));
            }

            return hex.toString();

        } catch (NoSuchAlgorithmException e) {

            // every Java installation must include SHA-256
            throw new IllegalStateException("SHA-256 is not available.", e);
        }
    }
}
