package jeepsync.exception;

/**
 * Thrown when something the user typed or chose is not valid,
 * for example an empty name, a negative amount or two identical stops.
 *
 * The message is written for the user and is shown on screen as is.
 */
public class InvalidInputException extends Exception {

    private static final long serialVersionUID = 1L;

    /** Creates the error with a message for the user. */
    public InvalidInputException(String message) {
        super(message);
    }
}
