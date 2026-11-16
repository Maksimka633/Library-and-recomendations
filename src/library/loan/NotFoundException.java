package library.loan;

/**
 * Не найден читатель, книга или открытая выдача.
 */
public class NotFoundException extends LibraryException {

    public NotFoundException(String message) {
        super(message);
    }
}
