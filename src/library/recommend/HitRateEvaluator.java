package library.recommend;

import library.loan.Library;
import library.model.Book;
import library.model.Loan;
import library.model.Reader;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeSet;

/**
 * Оценка качества рекомендаций метрикой Hit rate@5.
 * <p>
 * У каждого читателя скрываем 20% книг (но не меньше одной), матрицу строим по остальным
 * выдачам и просим 5 рекомендаций. Попадание — если хотя бы одна скрытая книга
 * оказалась среди этих пяти. Hit rate@5 = попадания / число проверенных читателей.
 * То же самое считается для базового варианта «самые популярные».
 * Читатели с одной книгой не проверяются: после скрытия их история была бы пустой.
 */
public final class HitRateEvaluator {

    public static final int K = 5;
    public static final double HIDE_SHARE = 0.2;

    private HitRateEvaluator() {
    }

    /** Итог проверки; доли считаются по всем разбиениям вместе. */
    public record Result(int readersTested, int recommenderHits, int popularHits) {

        public double recommenderRate() {
            return readersTested == 0 ? 0 : (double) recommenderHits / readersTested;
        }

        public double popularRate() {
            return readersTested == 0 ? 0 : (double) popularHits / readersTested;
        }
    }

    /**
     * @param splits сколько раз повторить проверку с разными случайными скрытыми книгами
     *               (одно разбиение на 50 читателях даёт шумный результат)
     * @param seed   начальное значение генератора: с ним результат воспроизводится
     */
    public static Result evaluate(Library library, int splits, long seed) {
        if (splits <= 0) {
            throw new IllegalArgumentException("Число разбиений должно быть положительным: " + splits);
        }
        Random random = new Random(seed);
        int tested = 0;
        int recommenderHits = 0;
        int popularHits = 0;

        for (int i = 0; i < splits; i++) {
            Map<Integer, Set<Integer>> hidden = hideBooks(library, random);
            Recommender recommender = new Recommender(library.getReaders(),
                    library.getCatalog().getAll(), trainLoans(library, hidden));

            for (Map.Entry<Integer, Set<Integer>> entry : hidden.entrySet()) {
                int readerId = entry.getKey();
                tested++;
                if (containsAny(recommender.recommend(readerId, K), entry.getValue())) {
                    recommenderHits++;
                }
                if (containsAny(recommender.popular(readerId, K), entry.getValue())) {
                    popularHits++;
                }
            }
        }
        return new Result(tested, recommenderHits, popularHits);
    }

    /** id читателя -> id скрытых книг. Читателей, у которых скрывать нечего, в карте нет. */
    private static Map<Integer, Set<Integer>> hideBooks(Library library, Random random) {
        Map<Integer, Set<Integer>> hidden = new HashMap<>();
        for (Reader reader : library.getReaders()) {
            Set<Integer> bookIds = new TreeSet<>();
            for (Loan loan : library.getLoansOf(reader.getId())) {
                bookIds.add(loan.getBook().getId());
            }
            if (bookIds.size() < 2) {
                continue;
            }
            List<Integer> shuffled = new ArrayList<>(bookIds);
            Collections.shuffle(shuffled, random);
            int count = Math.max(1, (int) (shuffled.size() * HIDE_SHARE));
            hidden.put(reader.getId(), new HashSet<>(shuffled.subList(0, count)));
        }
        return hidden;
    }

    /** Все выдачи, кроме тех, где книга скрыта от этого читателя. */
    private static List<Loan> trainLoans(Library library, Map<Integer, Set<Integer>> hidden) {
        List<Loan> train = new ArrayList<>();
        for (Loan loan : library.getAllLoans()) {
            Set<Integer> hiddenBooks = hidden.get(loan.getReader().getId());
            if (hiddenBooks == null || !hiddenBooks.contains(loan.getBook().getId())) {
                train.add(loan);
            }
        }
        return train;
    }

    private static boolean containsAny(List<Book> recommended, Set<Integer> bookIds) {
        for (Book book : recommended) {
            if (bookIds.contains(book.getId())) {
                return true;
            }
        }
        return false;
    }
}
