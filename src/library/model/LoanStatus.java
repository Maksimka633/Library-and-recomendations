package library.model;

/**
 * Состояние выдачи. Не хранится, а вычисляется из дат в {@link Loan#getStatus}.
 */
public enum LoanStatus {
    ACTIVE("на руках"),
    OVERDUE("просрочена"),
    RETURNED("возвращена");

    private final String title;

    LoanStatus(String title) {
        this.title = title;
    }

    public String getTitle() {
        return title;
    }
}
