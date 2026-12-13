package jeepsync.exception;

/**
 * Thrown when JeepSync's records cannot be read or saved: a data file
 * cannot be read or written (for example the disk is full or the file is
 * open in another program), or the database cannot be opened or queried.
 * It keeps the original IOException or SQLException as its cause.
 */
public class DataStorageException extends Exception {

    private static final long serialVersionUID = 1L;

    /** Creates the error with a message and the original cause. */
    public DataStorageException(String message, Throwable cause) {
        super(message, cause);
    }
}
