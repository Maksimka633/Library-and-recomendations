package library.model;

import java.util.Objects;

/**
 * Читатель библиотеки. Неизменяемый, равенство по id.
 */
public final class Reader {

    private final int id;
    private final String name;

    public Reader(int id, String name) {
        if (id <= 0) {
            throw new IllegalArgumentException("id читателя должен быть положительным числом: " + id);
        }
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Имя читателя не может быть пустым");
        }
        this.id = id;
        this.name = name.trim();
    }

    public int getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof Reader)) {
            return false;
        }
        return id == ((Reader) o).id;
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    @Override
    public String toString() {
        return String.format("Читатель #%d %s", id, name);
    }
}
