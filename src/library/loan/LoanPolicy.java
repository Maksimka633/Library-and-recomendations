package library.loan;

import library.model.Loan;

import java.time.LocalDate;
import java.util.Objects;

/**
 * Правила выдачи: срок, штраф за день просрочки, лимит книг на руках.
 */
public final class LoanPolicy {

    /** 14 дней, 10 руб. за день просрочки, не больше 5 книг. */
    public static final LoanPolicy DEFAULT = new LoanPolicy(14, 10, 5);

    private final int loanDays;
    private final long finePerDay;
    private final int maxActiveLoans;

    public LoanPolicy(int loanDays, long finePerDay, int maxActiveLoans) {
        if (loanDays <= 0) {
            throw new IllegalArgumentException("Срок выдачи должен быть положительным: " + loanDays);
        }
        if (finePerDay <= 0) {
            throw new IllegalArgumentException("Штраф за день должен быть положительным: " + finePerDay);
        }
        if (maxActiveLoans <= 0) {
            throw new IllegalArgumentException("Лимит книг должен быть положительным: " + maxActiveLoans);
        }
        this.loanDays = loanDays;
        this.finePerDay = finePerDay;
        this.maxActiveLoans = maxActiveLoans;
    }

    public LocalDate dueDateFor(LocalDate issueDate) {
        return Objects.requireNonNull(issueDate, "issueDate").plusDays(loanDays);
    }

    public long fineFor(Loan loan, LocalDate today) {
        return Objects.requireNonNull(loan, "loan").getOverdueDays(today) * finePerDay;
    }

    public int getLoanDays() {
        return loanDays;
    }

    public long getFinePerDay() {
        return finePerDay;
    }

    public int getMaxActiveLoans() {
        return maxActiveLoans;
    }

    @Override
    public String toString() {
        return String.format("срок %d дн., штраф %d руб./день, не больше %d книг",
                loanDays, finePerDay, maxActiveLoans);
    }
}
