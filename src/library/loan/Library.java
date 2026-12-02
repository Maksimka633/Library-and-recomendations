package library.loan;

import library.catalog.BookCatalog;
import library.model.Book;
import library.model.Loan;
import library.model.LoanStatus;
import library.model.Reader;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Библиотека: читатели, выдача и возврат книг, просрочки и штрафы.
 * <p>
 * Книги берутся из каталога, каждая в одном экземпляре. Читателю не выдают книги,
 * если у него есть просрочка, неоплаченный штраф или уже максимум книг на руках.
 * Долг = сумма штрафов по всем выдачам минус оплаченное.
 */
public class Library {

    private final BookCatalog catalog;
    private final LoanPolicy policy;

    private final Map<Integer, Reader> readersById = new LinkedHashMap<>();
    private final List<Loan> loans = new ArrayList<>(); // id выдачи = индекс + 1
    private final Map<Integer, Integer> activeLoanIdByBookId = new HashMap<>();
    private final Map<Integer, Long> paidByReaderId = new HashMap<>();

    public Library(BookCatalog catalog) {
        this(catalog, LoanPolicy.DEFAULT);
    }

    public Library(BookCatalog catalog, LoanPolicy policy) {
        this.catalog = Objects.requireNonNull(catalog, "catalog");
        this.policy = Objects.requireNonNull(policy, "policy");
    }

    public BookCatalog getCatalog() {
        return catalog;
    }

    public LoanPolicy getPolicy() {
        return policy;
    }

    // ---------- Читатели ----------

    public void addReader(Reader reader) {
        Objects.requireNonNull(reader, "reader");
        if (readersById.containsKey(reader.getId())) {
            throw new IllegalArgumentException(
                    "Читатель с id " + reader.getId() + " уже зарегистрирован");
        }
        readersById.put(reader.getId(), reader);
    }

    public void addAllReaders(Collection<Reader> readers) {
        for (Reader reader : readers) {
            addReader(reader);
        }
    }

    public Optional<Reader> findReader(int readerId) {
        return Optional.ofNullable(readersById.get(readerId));
    }

    public List<Reader> getReaders() {
        return List.copyOf(readersById.values());
    }

    // ---------- Выдача и возврат ----------

    public Loan issueBook(int readerId, int bookId, LocalDate date) {
        Objects.requireNonNull(date, "date");
        Reader reader = requireReader(readerId);
        Book book = catalog.findById(bookId).orElseThrow(
                () -> new NotFoundException("Книга с id " + bookId + " не найдена в каталоге"));

        Integer activeLoanId = activeLoanIdByBookId.get(bookId);
        if (activeLoanId != null) {
            throw new LoanDeniedException("Книга «" + book.getTitle() + "» уже выдана, срок возврата "
                    + getLoanById(activeLoanId).getDueDate());
        }
        checkCanBorrow(reader, date);

        Loan loan = new Loan(loans.size() + 1, reader, book, date, policy.dueDateFor(date));
        loans.add(loan);
        activeLoanIdByBookId.put(bookId, loan.getId());
        return loan;
    }

    public Loan returnBook(int bookId, LocalDate date) {
        Objects.requireNonNull(date, "date");
        Integer loanId = activeLoanIdByBookId.get(bookId);
        if (loanId == null) {
            throw new NotFoundException("Книга с id " + bookId + " сейчас не выдана, возвращать нечего");
        }
        Loan closed = getLoanById(loanId).returned(date);
        loans.set(loanId - 1, closed);
        activeLoanIdByBookId.remove(bookId);
        return closed;
    }

    public boolean isAvailable(int bookId) {
        return catalog.findById(bookId).isPresent() && !activeLoanIdByBookId.containsKey(bookId);
    }

    private void checkCanBorrow(Reader reader, LocalDate date) {
        List<Loan> active = getActiveLoans(reader.getId());
        long overdue = active.stream()
                .filter(loan -> loan.getStatus(date) == LoanStatus.OVERDUE)
                .count();
        if (overdue > 0) {
            throw new LoanDeniedException(reader.getName()
                    + ": выдача запрещена — просроченных книг на руках: " + overdue);
        }
        long debt = getDebt(reader.getId(), date);
        if (debt > 0) {
            throw new UnpaidFineException(reader.getName()
                    + ": выдача запрещена — неоплаченный штраф " + debt + " руб.", debt);
        }
        if (active.size() >= policy.getMaxActiveLoans()) {
            throw new LoanDeniedException(reader.getName() + ": на руках уже "
                    + policy.getMaxActiveLoans() + " книг(и), больше выдать нельзя");
        }
    }

    // ---------- Списки выдач ----------

    public Optional<Loan> findLoan(int loanId) {
        if (loanId <= 0 || loanId > loans.size()) {
            return Optional.empty();
        }
        return Optional.of(loans.get(loanId - 1));
    }

    /** Все выдачи, включая закрытые. Используется для рекомендаций. */
    public List<Loan> getAllLoans() {
        return List.copyOf(loans);
    }

    public List<Loan> getLoansOf(int readerId) {
        requireReader(readerId);
        List<Loan> result = new ArrayList<>();
        for (Loan loan : loans) {
            if (loan.getReader().getId() == readerId) {
                result.add(loan);
            }
        }
        return List.copyOf(result);
    }

    public List<Loan> getActiveLoans(int readerId) {
        List<Loan> result = new ArrayList<>();
        for (Loan loan : getLoansOf(readerId)) {
            if (!loan.isReturned()) {
                result.add(loan);
            }
        }
        return List.copyOf(result);
    }

    public List<Loan> getOverdueLoans(LocalDate today) {
        Objects.requireNonNull(today, "today");
        List<Loan> result = new ArrayList<>();
        for (Loan loan : loans) {
            if (loan.getStatus(today) == LoanStatus.OVERDUE) {
                result.add(loan);
            }
        }
        return List.copyOf(result);
    }

    // ---------- Штрафы ----------

    public long getTotalFines(int readerId, LocalDate today) {
        long total = 0;
        for (Loan loan : getLoansOf(readerId)) {
            total += policy.fineFor(loan, today);
        }
        return total;
    }

    public long getPaid(int readerId) {
        requireReader(readerId);
        return paidByReaderId.getOrDefault(readerId, 0L);
    }

    public long getDebt(int readerId, LocalDate today) {
        return Math.max(0, getTotalFines(readerId, today) - getPaid(readerId));
    }

    /** Оплата штрафа, можно частями. Возвращает оставшийся долг. */
    public long payFine(int readerId, long amount, LocalDate today) {
        long debt = getDebt(readerId, today);
        if (amount <= 0) {
            throw new IllegalArgumentException("Сумма оплаты должна быть положительной: " + amount);
        }
        if (amount > debt) {
            throw new IllegalArgumentException(
                    "Сумма оплаты " + amount + " руб. больше долга " + debt + " руб.");
        }
        paidByReaderId.merge(readerId, amount, Long::sum);
        return debt - amount;
    }

    // ---------- Вспомогательное ----------

    private Reader requireReader(int readerId) {
        Reader reader = readersById.get(readerId);
        if (reader == null) {
            throw new NotFoundException("Читатель с id " + readerId + " не найден");
        }
        return reader;
    }

    private Loan getLoanById(int loanId) {
        return loans.get(loanId - 1);
    }
}
