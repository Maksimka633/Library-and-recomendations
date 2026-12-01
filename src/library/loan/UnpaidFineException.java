package library.loan;

/**
 * Книгу выдать нельзя, потому что у читателя неоплаченный штраф.
 * Отдельный тип нужен, чтобы интерфейс мог отличить эту причину от остальных.
 */
public class UnpaidFineException extends LoanDeniedException {

    private final long debt;

    public UnpaidFineException(String message, long debt) {
        super(message);
        this.debt = debt;
    }

    /** Сумма долга в рублях. */
    public long getDebt() {
        return debt;
    }
}
