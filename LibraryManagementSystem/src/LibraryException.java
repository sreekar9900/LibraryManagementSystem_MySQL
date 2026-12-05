/**
 * Checked exception used for every business-rule failure in the library
 * (duplicate ID, book not available, student not found, and so on).
 *
 * The message is always written so that it can be shown directly to the user.
 */
public class LibraryException extends Exception {

    private static final long serialVersionUID = 1L;

    public LibraryException(String message) {
        super(message);
    }
}
