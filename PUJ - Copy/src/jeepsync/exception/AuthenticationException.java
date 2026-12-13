package jeepsync.exception;

/**
 * Thrown when signing in fails: the username does not exist
 * or the password is wrong.
 */
public class AuthenticationException extends Exception {

    private static final long serialVersionUID = 1L;

    /** Creates the error with a message for the user. */
    public AuthenticationException(String message) {
        super(message);
    }
}
