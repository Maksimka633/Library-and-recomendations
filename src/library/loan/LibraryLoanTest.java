package library.loan;

import library.catalog.BookCatalog;
import library.model.Book;
import library.model.Loan;
import library.model.LoanStatus;
import library.model.Reader;

import java.io.IOException;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;

/**
 * Тесты модуля выдач и штрафов. При ошибках процесс завершается с кодом 1.
 */
public class LibraryLoanTest {

    // Даты фиксированы, чтобы результат не зависел от дня запуска. Срок возврата — 15.09.
    private static final LocalDate DAY_0 = LocalDate.of(2026, 9, 1);
    private static final LocalDate DUE = DAY_0.plusDays(14);

    private static int passed = 0;
    private static int failed = 0;

    public static void main(String[] args) {
        // Модель
        run("reader: blank name is rejected", LibraryLoanTest::readerRejectsBlankName);
        run("reader: non-positive id is rejected", LibraryLoanTest::readerRejectsBadId);
        run("reader: equality is based on id", LibraryLoanTest::readerEqualityById);
        run("policy: non-positive values are rejected", LibraryLoanTest::policyRejectsBadValues);

        // Выдача
        run("issue: due date is issue date + 14 days", LibraryLoanTest::issueSetsDueDate);
        run("issue: unknown reader is rejected", LibraryLoanTest::issueUnknownReader);
        run("issue: unknown book is rejected", LibraryLoanTest::issueUnknownBook);
        run("issue: book already on loan is rejected", LibraryLoanTest::issueBookAlreadyLoaned);
        run("issue: limit of 5 books", LibraryLoanTest::issueLimit);
        run("issue: duplicate reader id is rejected", LibraryLoanTest::duplicateReaderRejected);

        // Возврат
        run("return: book becomes available again", LibraryLoanTest::returnMakesBookAvailable);
        run("return: book that is not on loan is rejected", LibraryLoanTest::returnNotLoaned);
        run("return: return date before issue date is rejected", LibraryLoanTest::returnBeforeIssue);
        run("return: the same book cannot be returned twice", LibraryLoanTest::returnTwice);

        // Сценарии просрочки
        run("overdue: returned early -> no fine", LibraryLoanTest::returnedEarlyNoFine);
        run("overdue: returned on due date -> no fine", LibraryLoanTest::returnedOnDueDateNoFine);
        run("overdue: returned 1 day late -> 10 rub", LibraryLoanTest::returnedOneDayLate);
        run("overdue: returned 10 days late -> 100 rub", LibraryLoanTest::returnedTenDaysLate);
        run("overdue: status ACTIVE -> OVERDUE -> RETURNED", LibraryLoanTest::statusLifecycle);
        run("overdue: fine grows while book is not returned", LibraryLoanTest::fineGrowsWhileNotReturned);
        run("overdue: fine stops growing after return", LibraryLoanTest::fineStopsAfterReturn);
        run("overdue: list of overdue loans", LibraryLoanTest::overdueList);
        run("overdue: reader with overdue book is blocked", LibraryLoanTest::overdueReaderBlocked);
        run("overdue: unpaid fine blocks, payment unblocks", LibraryLoanTest::unpaidFineBlocksPaymentUnblocks);
        run("overdue: unpaid fine is a separate exception type", LibraryLoanTest::unpaidFineException);
        run("overdue: partial payment keeps reader blocked", LibraryLoanTest::partialPayment);
        run("overdue: payment larger than debt is rejected", LibraryLoanTest::overpaymentRejected);
        run("overdue: fines of several books are summed", LibraryLoanTest::finesAreSummed);
        run("overdue: custom policy changes fine", LibraryLoanTest::customPolicy);

        // Данные для рекомендаций
        run("history: all loans include returned ones", LibraryLoanTest::historyIncludesReturned);
        run("history: getAllLoans is unmodifiable", LibraryLoanTest::allLoansUnmodifiable);

        // Загрузка читателей
        run("csv: valid reader line is parsed", LibraryLoanTest::csvParsesReader);
        run("csv: wrong field count mentions line number", LibraryLoanTest::csvWrongFieldCount);
        run("csv: non-numeric id mentions line number", LibraryLoanTest::csvBadId);
        run("csv: bundled data has 50+ readers", LibraryLoanTest::bundledReaders);

        System.out.println();
        System.out.println("Passed: " + passed + ", failed: " + failed);
        if (failed > 0) {
            System.exit(1);
        }
    }

    // ---------- Модель ----------

    private static void readerRejectsBlankName() {
        assertThrows(IllegalArgumentException.class, () -> new Reader(1, "   "));
    }

    private static void readerRejectsBadId() {
        assertThrows(IllegalArgumentException.class, () -> new Reader(0, "Анна"));
    }

    private static void readerEqualityById() {
        assertEquals(new Reader(1, "Анна"), new Reader(1, "Другое имя"));
    }

    private static void policyRejectsBadValues() {
        assertThrows(IllegalArgumentException.class, () -> new LoanPolicy(0, 10, 5));
        assertThrows(IllegalArgumentException.class, () -> new LoanPolicy(14, 0, 5));
        assertThrows(IllegalArgumentException.class, () -> new LoanPolicy(14, 10, 0));
    }

    // ---------- Выдача ----------

    private static void issueSetsDueDate() {
        Library library = sampleLibrary();
        Loan loan = library.issueBook(1, 1, DAY_0);
        assertEquals(DUE, loan.getDueDate());
        assertEquals(LoanStatus.ACTIVE, loan.getStatus(DAY_0));
        assertTrue(!library.isAvailable(1));
    }

    private static void issueUnknownReader() {
        Library library = sampleLibrary();
        assertThrows(NotFoundException.class, () -> library.issueBook(999, 1, DAY_0));
    }

    private static void issueUnknownBook() {
        Library library = sampleLibrary();
        assertThrows(NotFoundException.class, () -> library.issueBook(1, 999, DAY_0));
    }

    private static void issueBookAlreadyLoaned() {
        Library library = sampleLibrary();
        library.issueBook(1, 1, DAY_0);
        LoanDeniedException e = assertThrows(LoanDeniedException.class,
                () -> library.issueBook(2, 1, DAY_0));
        assertTrue(e.getMessage().contains("уже выдана"));
    }

    private static void issueLimit() {
        Library library = sampleLibrary();
        for (int bookId = 1; bookId <= 5; bookId++) {
            library.issueBook(1, bookId, DAY_0);
        }
        LoanDeniedException e = assertThrows(LoanDeniedException.class,
                () -> library.issueBook(1, 6, DAY_0));
        assertTrue(e.getMessage().contains("больше выдать нельзя"));
        // Вернул одну — можно взять ещё
        library.returnBook(1, DAY_0.plusDays(1));
        library.issueBook(1, 6, DAY_0.plusDays(1));
        assertEquals(5, library.getActiveLoans(1).size());
    }

    private static void duplicateReaderRejected() {
        Library library = sampleLibrary();
        assertThrows(IllegalArgumentException.class, () -> library.addReader(new Reader(1, "Кто-то")));
    }

    // ---------- Возврат ----------

    private static void returnMakesBookAvailable() {
        Library library = sampleLibrary();
        library.issueBook(1, 1, DAY_0);
        library.returnBook(1, DAY_0.plusDays(3));
        assertTrue(library.isAvailable(1));
        library.issueBook(2, 1, DAY_0.plusDays(3));   // другой читатель может взять эту книгу
    }

    private static void returnNotLoaned() {
        Library library = sampleLibrary();
        assertThrows(NotFoundException.class, () -> library.returnBook(1, DAY_0));
    }

    private static void returnBeforeIssue() {
        Library library = sampleLibrary();
        library.issueBook(1, 1, DAY_0);
        assertThrows(IllegalArgumentException.class, () -> library.returnBook(1, DAY_0.minusDays(1)));
        assertTrue(!library.isAvailable(1));          // неудачный возврат ничего не испортил
    }

    private static void returnTwice() {
        Library library = sampleLibrary();
        library.issueBook(1, 1, DAY_0);
        library.returnBook(1, DAY_0.plusDays(1));
        assertThrows(NotFoundException.class, () -> library.returnBook(1, DAY_0.plusDays(2)));
    }

    // ---------- Сценарии просрочки ----------

    private static void returnedEarlyNoFine() {
        Library library = sampleLibrary();
        library.issueBook(1, 1, DAY_0);
        Loan loan = library.returnBook(1, DAY_0.plusDays(5));
        assertEquals(0L, loan.getOverdueDays(DAY_0.plusDays(100)));
        assertEquals(0L, library.getDebt(1, DAY_0.plusDays(100)));
    }

    private static void returnedOnDueDateNoFine() {
        Library library = sampleLibrary();
        library.issueBook(1, 1, DAY_0);
        library.returnBook(1, DUE);
        assertEquals(0L, library.getDebt(1, DUE));
    }

    private static void returnedOneDayLate() {
        Library library = sampleLibrary();
        library.issueBook(1, 1, DAY_0);
        Loan loan = library.returnBook(1, DUE.plusDays(1));
        assertEquals(1L, loan.getOverdueDays(DUE.plusDays(1)));
        assertEquals(10L, library.getDebt(1, DUE.plusDays(1)));
    }

    private static void returnedTenDaysLate() {
        Library library = sampleLibrary();
        library.issueBook(1, 1, DAY_0);
        library.returnBook(1, DUE.plusDays(10));
        assertEquals(100L, library.getDebt(1, DUE.plusDays(10)));
    }

    private static void statusLifecycle() {
        Library library = sampleLibrary();
        Loan loan = library.issueBook(1, 1, DAY_0);
        assertEquals(LoanStatus.ACTIVE, loan.getStatus(DUE));               // в день срока ещё не просрочка
        assertEquals(LoanStatus.OVERDUE, loan.getStatus(DUE.plusDays(1)));
        Loan returned = library.returnBook(1, DUE.plusDays(2));
        assertEquals(LoanStatus.RETURNED, returned.getStatus(DUE.plusDays(2)));
    }

    private static void fineGrowsWhileNotReturned() {
        Library library = sampleLibrary();
        library.issueBook(1, 1, DAY_0);
        assertEquals(0L, library.getDebt(1, DUE));
        assertEquals(30L, library.getDebt(1, DUE.plusDays(3)));
        assertEquals(70L, library.getDebt(1, DUE.plusDays(7)));
    }

    private static void fineStopsAfterReturn() {
        Library library = sampleLibrary();
        library.issueBook(1, 1, DAY_0);
        library.returnBook(1, DUE.plusDays(4));
        assertEquals(40L, library.getDebt(1, DUE.plusDays(4)));
        assertEquals(40L, library.getDebt(1, DUE.plusDays(30)));   // через месяц долг тот же
    }

    private static void overdueList() {
        Library library = sampleLibrary();
        library.issueBook(1, 1, DAY_0);                    // срок 15.09
        library.issueBook(2, 2, DAY_0.plusDays(10));       // срок 25.09
        library.issueBook(3, 3, DAY_0);
        library.returnBook(3, DAY_0.plusDays(2));          // возвращена вовремя
        assertLoanBookIds(library.getOverdueLoans(DUE), new int[0]);
        assertLoanBookIds(library.getOverdueLoans(DUE.plusDays(1)), 1);
        assertLoanBookIds(library.getOverdueLoans(DUE.plusDays(11)), 1, 2);
    }

    private static void overdueReaderBlocked() {
        Library library = sampleLibrary();
        library.issueBook(1, 1, DAY_0);
        LocalDate late = DUE.plusDays(1);
        LoanDeniedException e = assertThrows(LoanDeniedException.class,
                () -> library.issueBook(1, 2, late));
        assertTrue(e.getMessage().contains("просроченных"));
        library.issueBook(2, 2, late);                            // другого читателя это не касается
    }

    private static void unpaidFineBlocksPaymentUnblocks() {
        Library library = sampleLibrary();
        library.issueBook(1, 1, DAY_0);
        LocalDate returnDay = DUE.plusDays(3);
        library.returnBook(1, returnDay);                         // книга сдана, но штраф 30 руб.
        LoanDeniedException e = assertThrows(LoanDeniedException.class,
                () -> library.issueBook(1, 2, returnDay));
        assertTrue(e.getMessage().contains("штраф 30"));
        assertEquals(0L, library.payFine(1, 30, returnDay));
        library.issueBook(1, 2, returnDay);                       // после оплаты выдача разрешена
        assertEquals(30L, library.getPaid(1));
    }

    private static void unpaidFineException() {
        Library library = sampleLibrary();
        library.issueBook(1, 1, DAY_0);
        LocalDate returnDay = DUE.plusDays(3);
        library.returnBook(1, returnDay);
        UnpaidFineException e = assertThrows(UnpaidFineException.class,
                () -> library.issueBook(1, 2, returnDay));
        assertEquals(30L, e.getDebt());

        // Просроченная книга на руках — другая причина отказа, это не «неоплаченный штраф»
        library.issueBook(2, 3, DAY_0);
        LoanDeniedException other = assertThrows(LoanDeniedException.class,
                () -> library.issueBook(2, 4, DUE.plusDays(1)));
        assertTrue(!(other instanceof UnpaidFineException));
    }

    private static void partialPayment() {
        Library library = sampleLibrary();
        library.issueBook(1, 1, DAY_0);
        LocalDate returnDay = DUE.plusDays(5);
        library.returnBook(1, returnDay);                         // штраф 50 руб.
        assertEquals(30L, library.payFine(1, 20, returnDay));
        assertThrows(LoanDeniedException.class, () -> library.issueBook(1, 2, returnDay));
    }

    private static void overpaymentRejected() {
        Library library = sampleLibrary();
        library.issueBook(1, 1, DAY_0);
        LocalDate returnDay = DUE.plusDays(1);
        library.returnBook(1, returnDay);                         // штраф 10 руб.
        assertThrows(IllegalArgumentException.class, () -> library.payFine(1, 11, returnDay));
        assertThrows(IllegalArgumentException.class, () -> library.payFine(1, 0, returnDay));
        assertEquals(10L, library.getDebt(1, returnDay));         // неудачная оплата ничего не изменила
    }

    private static void finesAreSummed() {
        Library library = sampleLibrary();
        library.issueBook(1, 1, DAY_0);
        library.issueBook(1, 2, DAY_0);
        library.returnBook(1, DUE.plusDays(2));                   // 20 руб.
        library.returnBook(2, DUE.plusDays(5));                   // 50 руб.
        assertEquals(70L, library.getDebt(1, DUE.plusDays(5)));
    }

    private static void customPolicy() {
        Library library = new Library(sampleCatalog(), new LoanPolicy(7, 25, 2));
        library.addReader(new Reader(1, "Анна"));
        Loan loan = library.issueBook(1, 1, DAY_0);
        assertEquals(DAY_0.plusDays(7), loan.getDueDate());
        library.returnBook(1, DAY_0.plusDays(9));                 // 2 дня просрочки * 25
        assertEquals(50L, library.getDebt(1, DAY_0.plusDays(9)));
    }

    // ---------- Данные для рекомендаций ----------

    private static void historyIncludesReturned() {
        Library library = sampleLibrary();
        library.issueBook(1, 1, DAY_0);
        library.issueBook(1, 2, DAY_0);
        library.returnBook(1, DAY_0.plusDays(3));
        library.issueBook(2, 1, DAY_0.plusDays(4));
        assertEquals(3, library.getAllLoans().size());
        assertLoanBookIds(library.getLoansOf(1), 1, 2);
        assertLoanBookIds(library.getActiveLoans(1), 2);
    }

    private static void allLoansUnmodifiable() {
        Library library = sampleLibrary();
        Loan loan = library.issueBook(1, 1, DAY_0);
        assertThrows(UnsupportedOperationException.class, () -> library.getAllLoans().add(loan));
    }

    // ---------- Загрузка читателей ----------

    private static void csvParsesReader() {
        Reader reader = ReaderCsvLoader.parseLine("7; Анна Иванова ", 2);
        assertEquals(7, reader.getId());
        assertEquals("Анна Иванова", reader.getName());
    }

    private static void csvWrongFieldCount() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> ReaderCsvLoader.parseLine("7;Анна;лишнее", 12));
        assertTrue(e.getMessage().contains("12"));
    }

    private static void csvBadId() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> ReaderCsvLoader.parseLine("abc;Анна", 5));
        assertTrue(e.getMessage().contains("5"));
    }

    private static void bundledReaders() {
        try {
            Library library = new Library(new BookCatalog());
            library.addAllReaders(ReaderCsvLoader.load(Path.of("data/readers.csv")));
            assertTrue(library.getReaders().size() >= 50);
        } catch (IOException e) {
            throw new AssertionError("Cannot read data/readers.csv (run tests from repo root): " + e);
        }
    }

    // ---------- Вспомогательное ----------

    private static BookCatalog sampleCatalog() {
        BookCatalog catalog = new BookCatalog();
        catalog.add(new Book(1, "Dune", "Frank Herbert", "Science Fiction", 1965));
        catalog.add(new Book(2, "The Hobbit", "J. R. R. Tolkien", "Fantasy", 1937));
        catalog.add(new Book(3, "Война и мир", "Лев Толстой", "Роман", 1869));
        catalog.add(new Book(4, "Мастер и Маргарита", "Михаил Булгаков", "Роман", 1967));
        catalog.add(new Book(5, "Пикник на обочине", "Стругацкие", "Фантастика", 1972));
        catalog.add(new Book(6, "Шерлок Холмс", "Артур Конан Дойл", "Детектив", 1892));
        return catalog;
    }

    private static Library sampleLibrary() {
        Library library = new Library(sampleCatalog());
        library.addReader(new Reader(1, "Анна"));
        library.addReader(new Reader(2, "Борис"));
        library.addReader(new Reader(3, "Вика"));
        return library;
    }

    private static void run(String name, Runnable test) {
        try {
            test.run();
            passed++;
            System.out.println("OK    " + name);
        } catch (AssertionError | RuntimeException e) {
            failed++;
            System.out.println("FAIL  " + name + "  ->  " + e);
        }
    }

    private static void assertLoanBookIds(List<Loan> loans, int... expectedBookIds) {
        int[] actual = loans.stream().mapToInt(loan -> loan.getBook().getId()).toArray();
        if (!java.util.Arrays.equals(expectedBookIds, actual)) {
            throw new AssertionError("expected book ids " + java.util.Arrays.toString(expectedBookIds)
                    + " but got " + java.util.Arrays.toString(actual));
        }
    }

    private static void assertEquals(Object expected, Object actual) {
        if (!expected.equals(actual)) {
            throw new AssertionError("expected <" + expected + "> but was <" + actual + ">");
        }
    }

    private static void assertTrue(boolean condition) {
        if (!condition) {
            throw new AssertionError("condition is false");
        }
    }

    private static <T extends Throwable> T assertThrows(Class<T> type, Runnable action) {
        try {
            action.run();
        } catch (Throwable t) {
            if (type.isInstance(t)) {
                return type.cast(t);
            }
            throw new AssertionError("expected " + type.getSimpleName() + " but got " + t);
        }
        throw new AssertionError("expected " + type.getSimpleName() + " but nothing was thrown");
    }
}
