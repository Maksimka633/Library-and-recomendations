package library.loan;

import library.model.Reader;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Загрузка читателей из CSV (UTF-8, разделитель «;», первая строка — заголовок): {@code id;имя}.
 */
public final class ReaderCsvLoader {
    private static final String SEPARATOR = ";";
    private static final int FIELDS_COUNT = 2;

    private ReaderCsvLoader() {
    }

    public static List<Reader> load(Path file) throws IOException {
        List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
        List<Reader> readers = new ArrayList<>();
        for (int i = 1; i < lines.size(); i++) {
            String line = lines.get(i);
            if (!line.isBlank()) {
                readers.add(parseLine(line, i + 1));
            }
        }
        return readers;
    }

    static Reader parseLine(String line, int lineNumber) {
        String[] parts = line.split(SEPARATOR, -1);
        if (parts.length != FIELDS_COUNT) {
            throw new IllegalArgumentException("Строка " + lineNumber + ": ожидается "
                    + FIELDS_COUNT + " поля, найдено " + parts.length);
        }
        try {
            return new Reader(Integer.parseInt(parts[0].trim()), parts[1]);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Строка " + lineNumber + ": " + e.getMessage(), e);
        }
    }
}
