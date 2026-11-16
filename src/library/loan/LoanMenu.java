package library.loan;

import library.model.Loan;
import library.model.Reader;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Scanner;

/**
 * Консольное подменю «Выдачи и штрафы». Вызывается из главного меню.
 * Дату можно ввести вручную, чтобы показать просрочку без ожидания.
 */
public final class LoanMenu {

    private final Library library;
    private final Scanner in;

    public LoanMenu(Library library, Scanner in) {
        this.library = library;
        this.in = in;
    }

    public void run() {
        while (true) {
            printMenu();
            if (!in.hasNextLine()) {
                return;
            }
            String choice = in.nextLine().trim();
            try {
                switch (choice) {
                    case "1" -> printReaders();
                    case "2" -> issueBook();
                    case "3" -> returnBook();
                    case "4" -> showReader();
                    case "5" -> payFine();
                    case "6" -> printOverdue();
                    case "0" -> {
                        return;
                    }
                    default -> System.out.println("Неизвестная команда: " + choice);
                }
            } catch (LibraryException | IllegalArgumentException e) {
                System.out.println("Ошибка: " + e.getMessage());
            }
        }
    }

    private void printMenu() {
        System.out.println();
        System.out.println("--- Выдачи и штрафы (" + library.getPolicy() + ") ---");
        System.out.println("1 - список читателей");
        System.out.println("2 - выдать книгу");
        System.out.println("3 - вернуть книгу");
        System.out.println("4 - книги на руках и долг читателя");
        System.out.println("5 - оплатить штраф");
        System.out.println("6 - просроченные выдачи");
        System.out.println("0 - назад");
        System.out.print("> ");
    }

    private void printReaders() {
        for (Reader reader : library.getReaders()) {
            System.out.println("  " + reader);
        }
    }

    private void issueBook() {
        int readerId = askInt("id читателя: ");
        int bookId = askInt("id книги: ");
        LocalDate date = askDate();
        Loan loan = library.issueBook(readerId, bookId, date);
        System.out.println("Выдано: " + loan);
    }

    private void returnBook() {
        int bookId = askInt("id книги: ");
        LocalDate date = askDate();
        Loan loan = library.returnBook(bookId, date);
        System.out.println("Возвращено: " + loan);
        long days = loan.getOverdueDays(date);
        if (days > 0) {
            System.out.println("Просрочка " + days + " дн., штраф "
                    + library.getPolicy().fineFor(loan, date) + " руб.");
        }
    }

    private void showReader() {
        int readerId = askInt("id читателя: ");
        LocalDate date = askDate();
        List<Loan> active = library.getActiveLoans(readerId);
        if (active.isEmpty()) {
            System.out.println("Книг на руках нет.");
        }
        for (Loan loan : active) {
            System.out.println("  " + loan + " [" + loan.getStatus(date).getTitle() + "]");
        }
        System.out.println("Долг: " + library.getDebt(readerId, date) + " руб.");
    }

    private void payFine() {
        int readerId = askInt("id читателя: ");
        LocalDate date = askDate();
        System.out.println("Долг: " + library.getDebt(readerId, date) + " руб.");
        long amount = askInt("Сумма оплаты: ");
        long left = library.payFine(readerId, amount, date);
        System.out.println("Оплачено. Остаток долга: " + left + " руб.");
    }

    private void printOverdue() {
        LocalDate date = askDate();
        List<Loan> overdue = library.getOverdueLoans(date);
        if (overdue.isEmpty()) {
            System.out.println("Просроченных выдач нет.");
        }
        for (Loan loan : overdue) {
            System.out.println("  " + loan + ", просрочка " + loan.getOverdueDays(date)
                    + " дн., штраф " + library.getPolicy().fineFor(loan, date) + " руб.");
        }
    }

    private String ask(String prompt) {
        System.out.print(prompt);
        return in.hasNextLine() ? in.nextLine().trim() : "";
    }

    private int askInt(String prompt) {
        String text = ask(prompt);
        try {
            return Integer.parseInt(text);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Нужно целое число: " + text);
        }
    }

    private LocalDate askDate() {
        String text = ask("Дата ГГГГ-ММ-ДД (Enter - сегодня): ");
        if (text.isEmpty()) {
            return LocalDate.now();
        }
        try {
            return LocalDate.parse(text);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Дата должна быть в формате ГГГГ-ММ-ДД: " + text);
        }
    }
}
