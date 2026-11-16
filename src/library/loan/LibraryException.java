package library.loan;

/**
 * Общий родитель ошибок модуля выдач.
 */
public class LibraryException extends RuntimeException {

    public LibraryException(String message) {
        super(message);
    }
}
