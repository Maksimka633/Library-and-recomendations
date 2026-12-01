package library.recommend;

import library.catalog.BookCatalog;
import library.loan.Library;
import library.model.Book;
import library.model.Reader;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * Синтетическая история выдач, чтобы было на чём считать рекомендации.
 * <p>
 * У каждого читателя 1–2 любимых жанра: около 80% его книг из них, остальные случайные.
 * Внутри списка книги выбираются с перекосом к началу каталога, поэтому появляются
 * «бестселлеры» — иначе базовый вариант «самые популярные» был бы бессмысленно слабым.
 * Выдачи проходят через {@link Library#issueBook} и {@link Library#returnBook}
 * и возвращаются в срок, так что штрафов и просрочек не создают.
 * При одинаковом seed данные всегда одинаковые.
 */
public final class SyntheticLoans {

    private static final LocalDate START = LocalDate.of(2026, 1, 1);
    private static final int MIN_BOOKS_PER_READER = 8;
    private static final int MAX_BOOKS_PER_READER = 15;
    private static final double FAVORITE_SHARE = 0.8;

    private SyntheticLoans() {
    }

    public static void fill(Library library, long seed) {
        Random random = new Random(seed);
        BookCatalog catalog = library.getCatalog();
        List<String> genres = new ArrayList<>(catalog.getGenres());
        List<Book> allBooks = catalog.getAll();

        for (Reader reader : library.getReaders()) {
            // Любимые жанры (могут совпасть — тогда жанр один)
            Set<String> favoriteGenres = new LinkedHashSet<>();
            favoriteGenres.add(genres.get(random.nextInt(genres.size())));
            favoriteGenres.add(genres.get(random.nextInt(genres.size())));
            List<Book> favoriteBooks = new ArrayList<>();
            for (String genre : favoriteGenres) {
                favoriteBooks.addAll(catalog.searchByGenre(genre));
            }

            int total = Math.min(allBooks.size(),
                    MIN_BOOKS_PER_READER + random.nextInt(MAX_BOOKS_PER_READER - MIN_BOOKS_PER_READER + 1));
            int fromFavorites = Math.min(favoriteBooks.size(), (int) Math.round(total * FAVORITE_SHARE));

            Set<Book> chosen = new LinkedHashSet<>();
            while (chosen.size() < fromFavorites) {
                chosen.add(pick(favoriteBooks, random));
            }
            while (chosen.size() < total) {
                chosen.add(pick(allBooks, random));
            }

            // Даты нужны только для правдоподобия: читатель берёт книги одну за другой
            LocalDate date = START.plusDays(random.nextInt(120));
            for (Book book : chosen) {
                library.issueBook(reader.getId(), book.getId(), date);
                LocalDate back = date.plusDays(2 + random.nextInt(9)); // 2–10 дней, срок 14
                library.returnBook(book.getId(), back);
                date = back.plusDays(random.nextInt(4));
            }
        }
    }

    /** Случайная книга; r*r смещает выбор к началу списка. */
    private static Book pick(List<Book> books, Random random) {
        double r = random.nextDouble();
        return books.get((int) (books.size() * r * r));
    }
}
