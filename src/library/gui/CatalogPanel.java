package library.gui;

import library.catalog.SearchCriteria;
import library.loan.Library;
import library.model.Book;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.util.List;

/**
 * Вкладка «Каталог»: поиск по названию, автору, жанру и годам.
 * Пустые поля в поиске не учитываются.
 */
public final class CatalogPanel extends JPanel {

    private static final String ANY_GENRE = "(любой)";
    private static final String[] COLUMNS = {"id", "Название", "Автор", "Жанр", "Год", "Статус"};

    private final Library library;
    private final JTextField titleField = new JTextField(14);
    private final JTextField authorField = new JTextField(12);
    private final JComboBox<String> genreBox = new JComboBox<>();
    private final JTextField yearFromField = new JTextField(5);
    private final JTextField yearToField = new JTextField(5);
    private final JLabel statusLabel = new JLabel(" ");
    private final DefaultTableModel model = new DefaultTableModel(COLUMNS, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };

    public CatalogPanel(Library library) {
        super(new BorderLayout(8, 8));
        this.library = library;
        setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        genreBox.addItem(ANY_GENRE);
        for (String genre : library.getCatalog().getGenres()) {
            genreBox.addItem(genre);
        }

        JButton searchButton = new JButton("Найти");
        JButton resetButton = new JButton("Сбросить");
        searchButton.addActionListener(e -> search());
        resetButton.addActionListener(e -> reset());
        titleField.addActionListener(e -> search());
        authorField.addActionListener(e -> search());
        yearFromField.addActionListener(e -> search());
        yearToField.addActionListener(e -> search());

        JPanel form = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 4));
        form.add(new JLabel("Название:"));
        form.add(titleField);
        form.add(new JLabel("Автор:"));
        form.add(authorField);
        form.add(new JLabel("Жанр:"));
        form.add(genreBox);
        form.add(new JLabel("Год от:"));
        form.add(yearFromField);
        form.add(new JLabel("до:"));
        form.add(yearToField);
        form.add(searchButton);
        form.add(resetButton);

        JTable table = new JTable(model);
        table.setAutoCreateRowSorter(true);
        table.setRowHeight(22);
        table.getColumnModel().getColumn(0).setMaxWidth(50);
        table.getColumnModel().getColumn(1).setPreferredWidth(320);
        table.getColumnModel().getColumn(2).setPreferredWidth(180);
        table.getColumnModel().getColumn(4).setMaxWidth(70);
        table.getColumnModel().getColumn(5).setMaxWidth(110);

        add(form, BorderLayout.NORTH);
        add(new JScrollPane(table), BorderLayout.CENTER);
        add(statusLabel, BorderLayout.SOUTH);
        search();
    }

    /** Ищет по текущим полям формы. Вызывается и снаружи, чтобы обновить статусы «на руках». */
    public void search() {
        try {
            String genre = genreBox.getSelectedIndex() <= 0 ? null : (String) genreBox.getSelectedItem();
            SearchCriteria criteria = SearchCriteria.builder()
                    .title(titleField.getText())
                    .author(authorField.getText())
                    .genre(genre)
                    .yearFrom(parseYear(yearFromField))
                    .yearTo(parseYear(yearToField))
                    .build();
            List<Book> found = library.getCatalog().search(criteria);
            fill(found);
            statusLabel.setForeground(Color.DARK_GRAY);
            statusLabel.setText("Найдено книг: " + found.size());
        } catch (IllegalArgumentException e) {
            statusLabel.setForeground(Color.RED);
            statusLabel.setText("Ошибка: " + e.getMessage());
        }
    }

    private void reset() {
        titleField.setText("");
        authorField.setText("");
        yearFromField.setText("");
        yearToField.setText("");
        genreBox.setSelectedIndex(0);
        search();
    }

    private void fill(List<Book> books) {
        model.setRowCount(0);
        for (Book book : books) {
            model.addRow(new Object[]{book.getId(), book.getTitle(), book.getAuthor(), book.getGenre(),
                    book.getYear(), library.isAvailable(book.getId()) ? "в наличии" : "на руках"});
        }
    }

    private static Integer parseYear(JTextField field) {
        String text = field.getText().trim();
        if (text.isEmpty()) {
            return null;
        }
        try {
            return Integer.valueOf(text);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Год должен быть целым числом: " + text);
        }
    }
}
