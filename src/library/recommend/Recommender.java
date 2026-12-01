package library.recommend;

import library.model.Book;
import library.model.Loan;
import library.model.Reader;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Рекомендации книг по сходству читателей.
 * <p>
 * Выдачи образуют матрицу «читатель × книга»: строка — читатель, столбец — книга,
 * в ячейке 1, если читатель брал эту книгу (хотя бы раз), иначе 0.
 * Сходство двух читателей — косинус угла между их строками матрицы.
 * Оценка книги для читателя = сумма сходств со всеми читателями, которые её брали.
 * Книги, которые читатель уже брал, не рекомендуются.
 * <p>
 * Матрица строится один раз в конструкторе, поэтому для новых выдач нужен новый объект.
 */
public class Recommender {

    private final List<Reader> readers;
    private final List<Book> books;
    private final Map<Integer, Integer> rowByReaderId = new HashMap<>();
    private final int[][] matrix;

    public Recommender(Collection<Reader> readers, Collection<Book> books, Collection<Loan> loans) {
        this.readers = List.copyOf(Objects.requireNonNull(readers, "readers"));
        this.books = List.copyOf(Objects.requireNonNull(books, "books"));
        Objects.requireNonNull(loans, "loans");

        Map<Integer, Integer> colByBookId = new HashMap<>();
        for (int i = 0; i < this.readers.size(); i++) {
            rowByReaderId.put(this.readers.get(i).getId(), i);
        }
        for (int i = 0; i < this.books.size(); i++) {
            colByBookId.put(this.books.get(i).getId(), i);
        }

        matrix = new int[this.readers.size()][this.books.size()];
        for (Loan loan : loans) {
            Integer row = rowByReaderId.get(loan.getReader().getId());
            Integer col = colByBookId.get(loan.getBook().getId());
            if (row != null && col != null) {
                matrix[row][col] = 1;
            }
        }
    }

    /** Косинусное сходство читателей: от 0 (нет общих книг) до 1 (одинаковые истории). */
    public double similarity(int readerIdA, int readerIdB) {
        return cosine(matrix[rowOf(readerIdA)], matrix[rowOf(readerIdB)]);
    }

    /**
     * Не более n книг, которые стоит прочитать, от самой подходящей к менее подходящей.
     * Если у читателя нет истории (или нет похожих читателей), возвращает самые популярные.
     */
    public List<Book> recommend(int readerId, int n) {
        int me = rowOf(readerId);
        checkN(n);

        double[] score = new double[books.size()];
        for (int other = 0; other < readers.size(); other++) {
            if (other == me) {
                continue;
            }
            double sim = cosine(matrix[me], matrix[other]);
            if (sim > 0) {
                for (int col = 0; col < books.size(); col++) {
                    score[col] += sim * matrix[other][col];
                }
            }
        }
        List<Book> result = top(me, score, n);
        return result.isEmpty() ? popular(readerId, n) : result;
    }

    /** Базовый вариант: самые часто выдаваемые книги, которых читатель ещё не брал. */
    public List<Book> popular(int readerId, int n) {
        int me = rowOf(readerId);
        checkN(n);

        double[] score = new double[books.size()];
        for (int[] row : matrix) {
            for (int col = 0; col < books.size(); col++) {
                score[col] += row[col];
            }
        }
        return top(me, score, n);
    }

    /** Книги, которые читатель уже брал. */
    public List<Book> readBy(int readerId) {
        int[] row = matrix[rowOf(readerId)];
        List<Book> result = new ArrayList<>();
        for (int col = 0; col < books.size(); col++) {
            if (row[col] == 1) {
                result.add(books.get(col));
            }
        }
        return result;
    }

    /** Лучшие n непрочитанных книг с положительной оценкой; при равных оценках — порядок каталога. */
    private List<Book> top(int row, double[] score, int n) {
        List<Integer> cols = new ArrayList<>();
        for (int col = 0; col < books.size(); col++) {
            if (matrix[row][col] == 0 && score[col] > 0) {
                cols.add(col);
            }
        }
        cols.sort((a, b) -> Double.compare(score[b], score[a])); // сортировка устойчивая
        List<Book> result = new ArrayList<>();
        for (int i = 0; i < Math.min(n, cols.size()); i++) {
            result.add(books.get(cols.get(i)));
        }
        return result;
    }

    private static double cosine(int[] a, int[] b) {
        long dot = 0;
        long normA = 0;
        long normB = 0;
        for (int i = 0; i < a.length; i++) {
            dot += (long) a[i] * b[i];
            normA += (long) a[i] * a[i];
            normB += (long) b[i] * b[i];
        }
        if (normA == 0 || normB == 0) {
            return 0; // у читателя нет истории — сходства нет
        }
        return dot / (Math.sqrt(normA) * Math.sqrt(normB));
    }

    private int rowOf(int readerId) {
        Integer row = rowByReaderId.get(readerId);
        if (row == null) {
            throw new IllegalArgumentException("Читатель с id " + readerId + " не найден");
        }
        return row;
    }

    private static void checkN(int n) {
        if (n <= 0) {
            throw new IllegalArgumentException("Число рекомендаций должно быть положительным: " + n);
        }
    }
}
