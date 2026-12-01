package library.recommend;

import library.catalog.BookCatalog;
import library.catalog.BookCsvLoader;
import library.loan.Library;
import library.loan.ReaderCsvLoader;
import library.model.Book;
import library.model.Loan;
import library.model.Reader;

import java.io.IOException;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Тесты рекомендаций и метрики Hit rate@5 без внешних библиотек.
 * <p>
 * Запускать из корня репозитория (часть тестов читает data/books.csv и data/readers.csv):
 * {@code java -cp out library.recommend.RecommenderTest}.
 * При ошибках процесс завершается с кодом 1.
 */
public class RecommenderTest {

    private static final LocalDate DAY = LocalDate.of(2026, 9, 1);

    private static int passed = 0;
    private static int failed = 0;

    public static void main(String[] args) {
        // Сходство читателей
        run("similarity: same history -> 1", RecommenderTest::similarityOfSameHistory);
        run("similarity: no common books -> 0", RecommenderTest::similarityWithoutCommonBooks);
        run("similarity: cosine value and symmetry", RecommenderTest::similarityValue);
        run("similarity: reader without history -> 0", RecommenderTest::similarityOfEmptyHistory);

        // Рекомендации
        run("recommend: ranked by similarity", RecommenderTest::recommendRanking);
        run("recommend: limit n is respected", RecommenderTest::recommendLimit);
        run("recommend: already read books are excluded", RecommenderTest::recommendExcludesRead);
        run("recommend: no similar readers -> popular", RecommenderTest::recommendFallbackNoNeighbors);
        run("recommend: new reader -> popular", RecommenderTest::recommendColdStart);
        run("recommend: unknown reader is rejected", RecommenderTest::recommendUnknownReader);
        run("recommend: non-positive n is rejected", RecommenderTest::recommendBadN);
        run("popular: most borrowed, unread only", RecommenderTest::popularBaseline);
        run("history: returned loans are used too", RecommenderTest::returnedLoansCount);

        // Данные
        run("synthetic: 8-15 distinct books per reader", RecommenderTest::syntheticBooksPerReader);
        run("synthetic: no overdue and no fines", RecommenderTest::syntheticHasNoFines);
        run("synthetic: same seed -> same history", RecommenderTest::syntheticIsReproducible);

        // Метрика
        run("hit rate: hidden books are really hidden", RecommenderTest::hitRateHidesBooks);
        run("hit rate: reader with one book is skipped", RecommenderTest::hitRateSkipsShortHistory);
        run("hit rate: same seed -> same result", RecommenderTest::hitRateIsReproducible);
        run("hit rate: non-positive splits are rejected", RecommenderTest::hitRateBadSplits);
        run("hit rate: recommender beats popular baseline", RecommenderTest::recommenderBeatsBaseline);

        System.out.println();
        System.out.println("Passed: " + passed + ", failed: " + failed);
        if (failed > 0) {
            System.exit(1);
        }
    }

    // ---------- Сходство читателей ----------

    private static void similarityOfSameHistory() {
        Recommender r = sampleRecommender();
        assertNear(1.0, r.similarity(1, 1));
    }

    private static void similarityWithoutCommonBooks() {
        Recommender r = sampleRecommender();
        assertNear(0.0, r.similarity(1, 4)); // {1,2} и {5,6}
    }

    private static void similarityValue() {
        Recommender r = sampleRecommender();
        // {1,2} и {1,2,3}: 2 / (sqrt(2) * sqrt(3))
        assertNear(2 / Math.sqrt(6), r.similarity(1, 2));
        assertNear(r.similarity(1, 2), r.similarity(2, 1));
    }

    private static void similarityOfEmptyHistory() {
        Recommender r = sampleRecommender();
        assertNear(0.0, r.similarity(5, 1)); // читатель 5 ничего не брал
        assertNear(0.0, r.similarity(5, 5));
    }

    // ---------- Рекомендации ----------

    private static void recommendRanking() {
        Recommender r = sampleRecommender();
        // Читатель 1 {1,2}: читатель 2 {1,2,3} похож на 0.82, читатель 3 {1,4} — на 0.5
        assertBookIds(r.recommend(1, 5), 3, 4);
    }

    private static void recommendLimit() {
        Recommender r = sampleRecommender();
        assertBookIds(r.recommend(1, 1), 3);
    }

    private static void recommendExcludesRead() {
        Recommender r = sampleRecommender();
        for (Reader reader : sampleReaders()) {
            Set<Integer> read = new HashSet<>();
            for (Book book : r.readBy(reader.getId())) {
                read.add(book.getId());
            }
            for (Book book : r.recommend(reader.getId(), 6)) {
                assertTrue(!read.contains(book.getId()));
            }
        }
    }

    private static void recommendFallbackNoNeighbors() {
        Recommender r = sampleRecommender();
        // Читатель 4 {5,6} ни с кем не пересекается -> самые популярные из непрочитанных
        assertBookIds(r.recommend(4, 4), 1, 2, 3, 4);
    }

    private static void recommendColdStart() {
        Recommender r = sampleRecommender();
        assertBookIds(r.recommend(5, 3), 1, 2, 3);
    }

    private static void recommendUnknownReader() {
        Recommender r = sampleRecommender();
        assertThrows(IllegalArgumentException.class, () -> r.recommend(999, 5));
    }

    private static void recommendBadN() {
        Recommender r = sampleRecommender();
        assertThrows(IllegalArgumentException.class, () -> r.recommend(1, 0));
        assertThrows(IllegalArgumentException.class, () -> r.popular(1, -1));
    }

    private static void popularBaseline() {
        Recommender r = sampleRecommender();
        // Книга 1 брали трое, книга 2 — двое; читатель 1 их уже читал
        assertBookIds(r.popular(1, 5), 3, 4, 5, 6);
        assertBookIds(r.popular(5, 2), 1, 2);
    }

    private static void returnedLoansCount() {
        BookCatalog catalog = sampleCatalog();
        Library library = new Library(catalog);
        library.addAllReaders(sampleReaders());
        library.issueBook(1, 1, DAY);
        library.returnBook(1, DAY.plusDays(3));

        Recommender r = new Recommender(library.getReaders(), catalog.getAll(), library.getAllLoans());
        assertBookIds(r.readBy(1), 1);
    }

    // ---------- Данные ----------

    private static void syntheticBooksPerReader() {
        Library library = bundledLibrary();
        SyntheticLoans.fill(library, 42);
        for (Reader reader : library.getReaders()) {
            Set<Integer> bookIds = new HashSet<>();
            for (Loan loan : library.getLoansOf(reader.getId())) {
                bookIds.add(loan.getBook().getId());
            }
            assertTrue(bookIds.size() >= 8 && bookIds.size() <= 15);
            assertEquals(bookIds.size(), library.getLoansOf(reader.getId()).size());
        }
    }

    private static void syntheticHasNoFines() {
        Library library = bundledLibrary();
        SyntheticLoans.fill(library, 42);
        LocalDate today = LocalDate.of(2030, 1, 1);
        assertTrue(library.getOverdueLoans(today).isEmpty());
        for (Reader reader : library.getReaders()) {
            assertEquals(0L, library.getDebt(reader.getId(), today));
            assertTrue(library.getActiveLoans(reader.getId()).isEmpty());
        }
    }

    private static void syntheticIsReproducible() {
        Library first = bundledLibrary();
        Library second = bundledLibrary();
        SyntheticLoans.fill(first, 42);
        SyntheticLoans.fill(second, 42);
        assertEquals(first.getAllLoans().size(), second.getAllLoans().size());
        for (int i = 0; i < first.getAllLoans().size(); i++) {
            assertEquals(first.getAllLoans().get(i).toString(), second.getAllLoans().get(i).toString());
        }
    }

    // ---------- Метрика ----------

    /**
     * Пять читателей с одинаковой историей из пяти книг. У каждого скрыта одна книга,
     * и она есть у остальных, поэтому рекомендация обязана её найти.
     * Если бы скрытая книга оставалась в матрице, она считалась бы прочитанной
     * и в рекомендации не попала — Hit rate был бы 0.
     */
    private static void hitRateHidesBooks() {
        BookCatalog catalog = sampleCatalog();
        Library library = new Library(catalog);
        for (int readerId = 1; readerId <= 5; readerId++) {
            library.addReader(new Reader(readerId, "Читатель " + readerId));
            for (int bookId = 1; bookId <= 5; bookId++) {
                library.issueBook(readerId, bookId, DAY);
                library.returnBook(bookId, DAY.plusDays(1));
            }
        }
        HitRateEvaluator.Result result = HitRateEvaluator.evaluate(library, 1, 1);
        assertEquals(5, result.readersTested());
        assertNear(1.0, result.recommenderRate());
    }

    private static void hitRateSkipsShortHistory() {
        BookCatalog catalog = sampleCatalog();
        Library library = new Library(catalog);
        library.addReader(new Reader(1, "Анна"));
        library.addReader(new Reader(2, "Борис")); // без выдач
        library.issueBook(1, 1, DAY);
        library.returnBook(1, DAY.plusDays(1));
        HitRateEvaluator.Result result = HitRateEvaluator.evaluate(library, 3, 1);
        assertEquals(0, result.readersTested());
        assertNear(0.0, result.recommenderRate());
    }

    private static void hitRateIsReproducible() {
        Library library = bundledLibrary();
        SyntheticLoans.fill(library, 42);
        assertEquals(HitRateEvaluator.evaluate(library, 3, 7), HitRateEvaluator.evaluate(library, 3, 7));
    }

    private static void hitRateBadSplits() {
        Library library = bundledLibrary();
        assertThrows(IllegalArgumentException.class, () -> HitRateEvaluator.evaluate(library, 0, 1));
    }

    private static void recommenderBeatsBaseline() {
        Library library = bundledLibrary();
        SyntheticLoans.fill(library, 42);
        HitRateEvaluator.Result result = HitRateEvaluator.evaluate(library, 20, 42);
        assertEquals(1000, result.readersTested());
        assertTrue(result.recommenderRate() > result.popularRate());
        assertTrue(result.recommenderRate() <= 1.0);
    }

    // ---------- Вспомогательное ----------

    private static BookCatalog sampleCatalog() {
        BookCatalog catalog = new BookCatalog();
        for (int id = 1; id <= 6; id++) {
            catalog.add(new Book(id, "Книга " + id, "Автор " + id, "Жанр", 2000 + id));
        }
        return catalog;
    }

    private static List<Reader> sampleReaders() {
        List<Reader> readers = new ArrayList<>();
        for (int id = 1; id <= 5; id++) {
            readers.add(new Reader(id, "Читатель " + id));
        }
        return readers;
    }

    /**
     * История (читатель: книги): 1: {1,2}, 2: {1,2,3}, 3: {1,4}, 4: {5,6}, 5: {} — нет истории.
     */
    private static Recommender sampleRecommender() {
        List<Reader> readers = sampleReaders();
        List<Book> books = sampleCatalog().getAll();
        int[][] history = {{1, 2}, {1, 2, 3}, {1, 4}, {5, 6}, {}};

        List<Loan> loans = new ArrayList<>();
        for (int i = 0; i < history.length; i++) {
            for (int bookId : history[i]) {
                loans.add(new Loan(loans.size() + 1, readers.get(i), books.get(bookId - 1), DAY, DAY.plusDays(14)));
            }
        }
        return new Recommender(readers, books, loans);
    }

    private static Library bundledLibrary() {
        try {
            BookCatalog catalog = new BookCatalog();
            catalog.addAll(BookCsvLoader.load(Path.of("data/books.csv")));
            Library library = new Library(catalog);
            library.addAllReaders(ReaderCsvLoader.load(Path.of("data/readers.csv")));
            return library;
        } catch (IOException e) {
            throw new IllegalStateException("Не удалось прочитать data/*.csv (запускайте из корня репозитория): " + e);
        }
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

    private static void assertBookIds(List<Book> books, int... expectedIds) {
        int[] actual = books.stream().mapToInt(Book::getId).toArray();
        if (!java.util.Arrays.equals(expectedIds, actual)) {
            throw new AssertionError("expected book ids " + java.util.Arrays.toString(expectedIds)
                    + " but got " + java.util.Arrays.toString(actual));
        }
    }

    private static void assertEquals(Object expected, Object actual) {
        if (!expected.equals(actual)) {
            throw new AssertionError("expected <" + expected + "> but was <" + actual + ">");
        }
    }

    private static void assertNear(double expected, double actual) {
        if (Math.abs(expected - actual) > 1e-9) {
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
