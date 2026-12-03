package test;

import library.gui.LoanPanel;
import library.loan.Library;
import library.catalog.BookCatalog;

import java.lang.reflect.Method;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;

public class GuiLogicTest {

    private static int passed = 0;
    private static int failed = 0;

    public static void main(String[] args) {
        run("GUI Логика: Парсинг пустой даты (должна вернуть сегодня)", GuiLogicTest::testEmptyDate);
        run("GUI Логика: Парсинг валидной даты", GuiLogicTest::testValidDate);
        run("GUI Логика: Парсинг невалидной даты (должна быть ошибка)", GuiLogicTest::testInvalidDate);
        run("GUI Логика: Парсинг целого числа из поля", GuiLogicTest::testParseInt);
        run("GUI Логика: Парсинг текста вместо числа (ошибка)", GuiLogicTest::testParseIntError);

        System.out.println("\nPassed: " + passed + ", failed: " + failed);
        if (failed > 0) {
            System.exit(1);
        }
    }

    // --- Тесты ---

    private static void testEmptyDate() {
        try {
            Library library = new Library(new BookCatalog());
            LoanPanel panel = new LoanPanel(library);

            // Получаем доступ к полю dateField
            java.lang.reflect.Field dateField = LoanPanel.class.getDeclaredField("dateField");
            dateField.setAccessible(true);
            javax.swing.JTextField field = (javax.swing.JTextField) dateField.get(panel);
            field.setText(""); // Пустая строка

            // Вызываем метод readDate
            Method readDate = LoanPanel.class.getDeclaredMethod("readDate");
            readDate.setAccessible(true);
            LocalDate result = (LocalDate) readDate.invoke(panel);

            assertEquals(LocalDate.now(), result);
        } catch (Exception e) {
            throw new AssertionError("Ошибка рефлексии: " + e.getMessage());
        }
    }

    private static void testValidDate() {
        try {
            Library library = new Library(new BookCatalog());
            LoanPanel panel = new LoanPanel(library);

            java.lang.reflect.Field dateField = LoanPanel.class.getDeclaredField("dateField");
            dateField.setAccessible(true);
            javax.swing.JTextField field = (javax.swing.JTextField) dateField.get(panel);
            field.setText("2026-12-31");

            Method readDate = LoanPanel.class.getDeclaredMethod("readDate");
            readDate.setAccessible(true);
            LocalDate result = (LocalDate) readDate.invoke(panel);

            assertEquals(LocalDate.of(2026, 12, 31), result);
        } catch (Exception e) {
            throw new AssertionError("Ошибка рефлексии: " + e.getMessage());
        }
    }

    private static void testInvalidDate() {
        try {
            Library library = new Library(new BookCatalog());
            LoanPanel panel = new LoanPanel(library);

            java.lang.reflect.Field dateField = LoanPanel.class.getDeclaredField("dateField");
            dateField.setAccessible(true);
            javax.swing.JTextField field = (javax.swing.JTextField) dateField.get(panel);
            field.setText("31.12.2026"); // Неверный формат

            Method readDate = LoanPanel.class.getDeclaredMethod("readDate");
            readDate.setAccessible(true);

            try {
                readDate.invoke(panel);
                throw new AssertionError("Должно было выброситься исключение");
            } catch (java.lang.reflect.InvocationTargetException e) {
                if (e.getCause() instanceof IllegalArgumentException) {
                    // Ожидаемое поведение
                } else {
                    throw new AssertionError("Ожидалось IllegalArgumentException, а получено: " + e.getCause());
                }
            }
        } catch (Exception e) {
            throw new AssertionError("Ошибка рефлексии: " + e.getMessage());
        }
    }

    private static void testParseInt() {
        try {
            javax.swing.JTextField field = new javax.swing.JTextField("123");
            Method readInt = LoanPanel.class.getDeclaredMethod("readInt", javax.swing.JTextField.class, String.class);
            readInt.setAccessible(true);
            int result = (int) readInt.invoke(null, field, "id книги");
            assertEquals(123, result);
        } catch (Exception e) {
            throw new AssertionError("Ошибка рефлексии: " + e.getMessage());
        }
    }

    private static void testParseIntError() {
        try {
            javax.swing.JTextField field = new javax.swing.JTextField("abc");
            Method readInt = LoanPanel.class.getDeclaredMethod("readInt", javax.swing.JTextField.class, String.class);
            readInt.setAccessible(true);

            try {
                readInt.invoke(null, field, "id книги");
                throw new AssertionError("Должно было выброситься исключение");
            } catch (java.lang.reflect.InvocationTargetException e) {
                if (e.getCause() instanceof IllegalArgumentException) {
                    // Ожидаемое поведение
                } else {
                    throw new AssertionError("Ожидалось IllegalArgumentException");
                }
            }
        } catch (Exception e) {
            throw new AssertionError("Ошибка рефлексии: " + e.getMessage());
        }
    }

    // --- Вспомогательные методы ---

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
}