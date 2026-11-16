package library.model;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Objects;
import java.util.Optional;

/**
 * Выдача книги читателю.
 * <p>
 * Объект неизменяемый: при возврате создаётся новая копия с датой возврата.
 * Текущая дата передаётся параметром, чтобы просрочку можно было проверять в тестах.
 */
public final class Loan {

    private final int id;
    private final Reader reader;
    private final Book book;
    private final LocalDate issueDate;
    private final LocalDate dueDate;
    private final LocalDate returnDate; // null, пока книга на руках

    public Loan(int id, Reader reader, Book book, LocalDate issueDate, LocalDate dueDate) {
        this(id, reader, book, issueDate, dueDate, null);
    }

    private Loan(int id, Reader reader, Book book, LocalDate issueDate, LocalDate dueDate,
                 LocalDate returnDate) {
        if (id <= 0) {
            throw new IllegalArgumentException("id выдачи должен быть положительным числом: " + id);
        }
        this.id = id;
        this.reader = Objects.requireNonNull(reader, "reader");
        this.book = Objects.requireNonNull(book, "book");
        this.issueDate = Objects.requireNonNull(issueDate, "issueDate");
        this.dueDate = Objects.requireNonNull(dueDate, "dueDate");
        if (dueDate.isBefore(issueDate)) {
            throw new IllegalArgumentException(
                    "Срок возврата " + dueDate + " раньше даты выдачи " + issueDate);
        }
        this.returnDate = returnDate;
    }

    /** Возвращает закрытую копию выдачи. */
    public Loan returned(LocalDate date) {
        Objects.requireNonNull(date, "date");
        if (isReturned()) {
            throw new IllegalStateException("Выдача #" + id + " уже закрыта " + returnDate);
        }
        if (date.isBefore(issueDate)) {
            throw new IllegalArgumentException(
                    "Дата возврата " + date + " раньше даты выдачи " + issueDate);
        }
        return new Loan(id, reader, book, issueDate, dueDate, date);
    }

    public boolean isReturned() {
        return returnDate != null;
    }

    public LoanStatus getStatus(LocalDate today) {
        Objects.requireNonNull(today, "today");
        if (isReturned()) {
            return LoanStatus.RETURNED;
        }
        return today.isAfter(dueDate) ? LoanStatus.OVERDUE : LoanStatus.ACTIVE;
    }

    /** Дни просрочки; после возврата больше не растут. */
    public long getOverdueDays(LocalDate today) {
        Objects.requireNonNull(today, "today");
        LocalDate end = isReturned() ? returnDate : today;
        return Math.max(0, ChronoUnit.DAYS.between(dueDate, end));
    }

    public int getId() {
        return id;
    }

    public Reader getReader() {
        return reader;
    }

    public Book getBook() {
        return book;
    }

    public LocalDate getIssueDate() {
        return issueDate;
    }

    public LocalDate getDueDate() {
        return dueDate;
    }

    public Optional<LocalDate> getReturnDate() {
        return Optional.ofNullable(returnDate);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof Loan)) {
            return false;
        }
        return id == ((Loan) o).id;
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    @Override
    public String toString() {
        String tail = isReturned()
                ? "возвращена " + returnDate
                : "вернуть до " + dueDate;
        return String.format("Выдача #%d: «%s» -> %s, выдана %s, %s",
                id, book.getTitle(), reader.getName(), issueDate, tail);
    }
}
