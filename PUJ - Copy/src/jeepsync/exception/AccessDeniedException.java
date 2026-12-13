package jeepsync.exception;

/**
 * Thrown when a user tries something their role does not allow,
 * for example a commuter opening the Report Viewer.
 *
 * It is unchecked (extends RuntimeException) because the screens already
 * hide these actions; reaching it means there is a mistake in the program.
 */
public class AccessDeniedException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    /** Creates the error with a message for the user. */
    public AccessDeniedException(String message) {
        super(message);
    }
}
