package library;
import library.catalog.BookCatalog;
import library.catalog.BookCsvLoader;
import library.catalog.SearchCriteria;
import library.loan.Library;
import library.loan.LoanMenu;
import library.loan.ReaderCsvLoader;
import library.model.Book;
import library.recommend.HitRateEvaluator;
import library.recommend.Recommender;
import library.recommend.SyntheticLoans;

import java.io.FileDescriptor;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Scanner;
public  final class Main {
    private static final String DEFAULT_DATA_FILE = "data/books.csv";

    private static final int MAX_PRINTED = 30;

    private static final String DEFAULT_READERS_FILE = "data/readers.csv";

    private static final long HISTORY_SEED = 42;
    private static final int RECOMMENDATIONS = 5;
    private static final int EVALUATION_SPLITS = 20;



    private Main() {
    }

    public static void main(String[] args) {
        // Вывод и ввод всегда в UTF-8, чтобы кириллица одинаково работала в разных консолях.
        System.setOut(new PrintStream(new FileOutputStream(FileDescriptor.out), true,
                StandardCharsets.UTF_8));
        System.setErr(new PrintStream(new FileOutputStream(FileDescriptor.err), true,
                StandardCharsets.UTF_8));

        Path dataFile = Path.of(args.length > 0 ? args[0] : DEFAULT_DATA_FILE);
        BookCatalog catalog = new BookCatalog();
        try {
            catalog.addAll(BookCsvLoader.load(dataFile));
        } catch (IOException | IllegalArgumentException e) {
            System.err.println("Не удалось загрузить каталог из " + dataFile + ": " + e.getMessage());
            System.exit(1);
            return;
        }
        System.out.println("Каталог загружен, книг: " + catalog.size());

        Path readersFile = Path.of(args.length > 1 ? args[1] : DEFAULT_READERS_FILE);
        Library library = new Library(catalog);
        try {
            library.addAllReaders(ReaderCsvLoader.load(readersFile));
        } catch (IOException | IllegalArgumentException e) {
            System.err.println("Не удалось загрузить читателей из " + readersFile + ": " + e.getMessage());
            System.exit(1);
            return;
        }
        System.out.println("Читателей: " + library.getReaders().size());

        // Истории выдач в файлах нет, поэтому создаём синтетическую (для рекомендаций).
        SyntheticLoans.fill(library, HISTORY_SEED);
        System.out.println("История выдач (синтетическая): " + library.getAllLoans().size());

        try (Scanner in = new Scanner(System.in, StandardCharsets.UTF_8)) {
            while (true) {
                printMenu();
                if (!in.hasNextLine()) {
                    return;
                }
                String choice = in.nextLine().trim();
                try {
                    switch (choice) {
                        case "1" -> printBooks(catalog.searchByTitle(
                                ask(in, "Название или его часть: ")));
                        case "2" -> printBooks(catalog.searchByAuthor(
                                ask(in, "Автор или его часть: ")));
                        case "3" -> printBooks(catalog.searchByGenre(
                                ask(in, "Жанр (полностью): ")));
                        case "4" -> combinedSearch(in, catalog);
                        case "5" -> System.out.println("Жанры: " + String.join(", ", catalog.getGenres()));
                        case "6" -> new LoanMenu(library, in).run();
                        case "7" -> showRecommendations(in, library);
                        case "8" -> showHitRate(library);
                        case "0" -> {
                            return;
                        }
                        default -> System.out.println("Неизвестная команда: " + choice);
                    }
                } catch (IllegalArgumentException e) {
                    System.out.println("Ошибка: " + e.getMessage());
                }
            }
        }
    }

    private static void printMenu() {
        System.out.println();
        System.out.println("1 - поиск по названию");
        System.out.println("2 - поиск по автору");
        System.out.println("3 - поиск по жанру");
        System.out.println("4 - комбинированный поиск (название, автор, жанр, годы)");
        System.out.println("5 - список жанров");
        System.out.println("6 - выдачи и штрафы");
        System.out.println("7 - рекомендации читателю");
        System.out.println("8 - качество рекомендаций (Hit rate@5)");
        System.out.println("0 - выход");
        System.out.print("> ");
    }

    private static void combinedSearch(Scanner in, BookCatalog catalog) {
        SearchCriteria criteria = SearchCriteria.builder()
                .title(ask(in, "Название (Enter - пропустить): "))
                .author(ask(in, "Автор (Enter - пропустить): "))
                .genre(ask(in, "Жанр (Enter - пропустить): "))
                .yearFrom(askYear(in, "Год издания от (Enter - пропустить): "))
                .yearTo(askYear(in, "Год издания до (Enter - пропустить): "))
                .build();
        if (criteria.isEmpty()) {
            System.out.println("Не задано ни одного условия поиска.");
        } else {
            printBooks(catalog.search(criteria));
        }
    }

    private static void showRecommendations(Scanner in, Library library) {
        int readerId = askInt(in, "id читателя: ");
        Recommender recommender = new Recommender(library.getReaders(),
                library.getCatalog().getAll(), library.getAllLoans());
        printList("Уже брал(а):", recommender.readBy(readerId));
        printList("Рекомендации (по сходству читателей):",
                recommender.recommend(readerId, RECOMMENDATIONS));
        printList("Для сравнения, самые популярные:",
                recommender.popular(readerId, RECOMMENDATIONS));
    }

    private static void showHitRate(Library library) {
        HitRateEvaluator.Result result = HitRateEvaluator.evaluate(library, EVALUATION_SPLITS, HISTORY_SEED);
        System.out.println("Hit rate@" + HitRateEvaluator.K + ": у каждого читателя скрыто "
                + (int) (HitRateEvaluator.HIDE_SHARE * 100) + "% книг, разбиений: " + EVALUATION_SPLITS
                + ", проверок: " + result.readersTested());
        System.out.println(String.format(Locale.ROOT, "  по сходству читателей:      %.3f (%d попаданий)",
                result.recommenderRate(), result.recommenderHits()));
        System.out.println(String.format(Locale.ROOT, "  «самые популярные» (база):  %.3f (%d попаданий)",
                result.popularRate(), result.popularHits()));
    }

    private static String ask(Scanner in, String prompt) {
        System.out.print(prompt);
        return in.hasNextLine() ? in.nextLine() : "";
    }

    private static int askInt(Scanner in, String prompt) {
        String text = ask(in, prompt).trim();
        try {
            return Integer.parseInt(text);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Нужно целое число: " + text);
        }
    }

    private static Integer askYear(Scanner in, String prompt) {
        String text = ask(in, prompt).trim();
        if (text.isEmpty()) {
            return null;
        }
        try {
            return Integer.valueOf(text);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Год должен быть целым числом: " + text);
        }
    }

    private static void printList(String title, List<Book> books) {
        System.out.println(title);
        if (books.isEmpty()) {
            System.out.println("  (пусто)");
        }
        for (Book book : books) {
            System.out.println("  " + book);
        }
    }

    private static void printBooks(List<Book> books) {
        if (books.isEmpty()) {
            System.out.println("Ничего не найдено.");
            return;
        }
        System.out.println("Найдено: " + books.size());
        for (int i = 0; i < Math.min(books.size(), MAX_PRINTED); i++) {
            System.out.println("  " + books.get(i));
        }
        if (books.size() > MAX_PRINTED) {
            System.out.println("  ... и ещё " + (books.size() - MAX_PRINTED));
        }
    }
}
