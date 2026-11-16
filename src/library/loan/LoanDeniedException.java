package library.loan;

/**
 * Книгу выдать нельзя; причина указана в сообщении.
 */
public class LoanDeniedException extends LibraryException {

    public LoanDeniedException(String message) {
        super(message);
    }
}
