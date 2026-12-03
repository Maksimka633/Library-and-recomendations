package test;

import library.loan.Library;
import library.loan.LoanDeniedException;
import library.loan.UnpaidFineException;

import library.catalog.BookCatalog;
import library.model.Book;
import library.model.Loan;
import library.model.Reader;

import java.time.LocalDate;

public class MyLibraryTest {

    private static int passed = 0;
    private static int failed = 0;

    public static void main(String[] args) {
        run("Выдача: успешная выдача книги", MyLibraryTest::testSuccessfulIssue);
        run("Выдача: запрет, если книга уже на руках", MyLibraryTest::testBookAlreadyIssued);
        run("Возврат: успешный возврат книги", MyLibraryTest::testSuccessfulReturn);
        run("Штраф: начисление за просрочку (3 дня)", MyLibraryTest::testFineCalculation);
        run("Штраф: блокировка выдачи при долге", MyLibraryTest::testBlockedByDebt);
        run("Штраф: успешная оплата долга", MyLibraryTest::testPayFine);

        System.out.println("\nPassed: " + passed + ", failed: " + failed);
        if (failed > 0) {
            System.exit(1);
        }
    }

    // --- Сами тесты ---

    private static void testSuccessfulIssue() {
        Library library = createTestLibrary();
        LocalDate today = LocalDate.of(2026, 10, 1);

        Loan loan = library.issueBook(1, 1, today);

        assertEquals(1, loan.getId());
        assertEquals(today.plusDays(14), loan.getDueDate());
        assertTrue(!library.isAvailable(1));
    }

    private static void testBookAlreadyIssued() {
        Library library = createTestLibrary();
        LocalDate today = LocalDate.of(2026, 10, 1);

        library.issueBook(1, 1, today);

        assertThrows(LoanDeniedException.class, () -> library.issueBook(2, 1, today));
    }

    private static void testSuccessfulReturn() {
        Library library = createTestLibrary();
        LocalDate today = LocalDate.of(2026, 10, 1);
        LocalDate returnDate = today.plusDays(5);

        library.issueBook(1, 1, today);
        Loan returnedLoan = library.returnBook(1, returnDate);

        assertTrue(returnedLoan.isReturned());
        assertTrue(library.isAvailable(1));
        assertEquals(0L, library.getDebt(1, returnDate));
    }

    private static void testFineCalculation() {
        Library library = createTestLibrary();
        LocalDate today = LocalDate.of(2026, 10, 1);
        LocalDate returnDate = today.plusDays(17); // 3 дня просрочки

        library.issueBook(1, 1, today);
        library.returnBook(1, returnDate);

        // Штраф по умолчанию: 10 руб. в день * 3 дня = 30 руб.
        assertEquals(30L, library.getDebt(1, returnDate));
    }

    private static void testBlockedByDebt() {
        Library library = createTestLibrary();
        LocalDate today = LocalDate.of(2026, 10, 1);
        LocalDate returnDate = today.plusDays(17);

        library.issueBook(1, 1, today);
        library.returnBook(1, returnDate); // появился долг 30 руб.

        // Пытаемся выдать вторую книгу — должна быть ошибка
        assertThrows(UnpaidFineException.class, () -> library.issueBook(1, 2, returnDate));
    }

    private static void testPayFine() {
        Library library = createTestLibrary();
        LocalDate today = LocalDate.of(2026, 10, 1);
        LocalDate returnDate = today.plusDays(17);

        library.issueBook(1, 1, today);
        library.returnBook(1, returnDate); // долг 30 руб.

        long remainingDebt = library.payFine(1, 20, returnDate);
        assertEquals(10L, remainingDebt);

        remainingDebt = library.payFine(1, 10, returnDate);
        assertEquals(0L, remainingDebt);

        // После оплаты долга книгу снова можно выдавать
        library.issueBook(1, 2, returnDate);
    }

    // --- Вспомогательные методы ---

    private static Library createTestLibrary() {
        BookCatalog catalog = new BookCatalog();
        catalog.add(new Book(1, "Книга 1", "Автор 1", "Жанр", 2020));
        catalog.add(new Book(2, "Книга 2", "Автор 2", "Жанр", 2021));

        Library library = new Library(catalog);
        library.addReader(new Reader(1, "Иван"));
        library.addReader(new Reader(2, "Мария"));

        return library;
    }

    private static void run(String name, Runnable test) {
        try {
            test.run();
            passed++;
            System.out.println("OK    " + name);
        } catch (AssertionError | RuntimeException e) {
            failed++;
            System.out.println("FAIL  " + name + "  ->  " + e.getMessage());
        }
    }

    private static void assertEquals(Object expected, Object actual) {
        if (!expected.equals(actual)) {
            throw new AssertionError("Ожидалось <" + expected + ">, а получено <" + actual + ">");
        }
    }

    private static void assertTrue(boolean condition) {
        if (!condition) {
            throw new AssertionError("Ожидалось true, но получено false");
        }
    }

    private static <T extends Throwable> T assertThrows(Class<T> type, Runnable action) {
        try {
            action.run();
        } catch (Throwable t) {
            if (type.isInstance(t)) {
                return type.cast(t);
            }
            throw new AssertionError("Ожидалось исключение " + type.getSimpleName() + ", но получено " + t.getClass().getSimpleName());
        }
        throw new AssertionError("Ожидалось исключение " + type.getSimpleName() + ", но ничего не выброшено");
    }
}