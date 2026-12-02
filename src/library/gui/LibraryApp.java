package library.gui;

import library.catalog.BookCatalog;
import library.catalog.BookCsvLoader;
import library.loan.Library;
import library.loan.ReaderCsvLoader;
import library.recommend.SyntheticLoans;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTabbedPane;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.plaf.basic.BasicButtonUI;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.Font;
import java.io.IOException;
import java.nio.file.Path;

/**
 * Графический интерфейс библиотеки. Запускать из корня репозитория (читает data/*.csv):
 * {@code java -cp out library.gui.LibraryApp [книги.csv читатели.csv]}.
 */
public final class LibraryApp {

    private static final String DEFAULT_BOOKS_FILE = "data/books.csv";
    private static final String DEFAULT_READERS_FILE = "data/readers.csv";
    private static final long HISTORY_SEED = 42; // как в консольном Main

    private LibraryApp() {
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> start(args));
    }

    private static void start(String[] args) {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception e) {
            // не получилось — останется стандартный вид
        }

        Library library;
        try {
            library = load(Path.of(args.length > 0 ? args[0] : DEFAULT_BOOKS_FILE),
                    Path.of(args.length > 1 ? args[1] : DEFAULT_READERS_FILE));
        } catch (IOException | IllegalArgumentException e) {
            JOptionPane.showMessageDialog(null,
                    "Не удалось загрузить данные: " + e.getMessage()
                            + "\nЗапускайте программу из корня репозитория, рядом с папкой data.",
                    "Ошибка", JOptionPane.ERROR_MESSAGE);
            System.exit(1);
            return;
        }

        CatalogPanel catalogPanel = new CatalogPanel(library);
        RecommendPanel recommendPanel = new RecommendPanel(library);
        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("Каталог", catalogPanel);
        tabs.addTab("Выдачи и штрафы", new LoanPanel(library));
        tabs.addTab("Рекомендации", recommendPanel);
        // После выдач статусы «на руках» и рекомендации могли измениться
        tabs.addChangeListener(e -> {
            catalogPanel.search();
            recommendPanel.refresh();
        });

        JFrame frame = new JFrame("Библиотека и система рекомендаций");
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        JPanel topBar = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 4));
        topBar.add(createHowToButton(frame));
        frame.add(topBar, BorderLayout.NORTH);
        frame.add(tabs, BorderLayout.CENTER);
        frame.setSize(1050, 650);
        frame.setLocationRelativeTo(null);
        frame.setVisible(true);
    }

    /** Чёрная кнопка с жёлтым текстом; BasicButtonUI, чтобы цвета работали в любой теме системы. */
    private static JButton createHowToButton(JFrame frame) {
        Color yellow = new Color(0xFFE81F);
        JButton button = new JButton("Как пользоваться");
        button.setUI(new BasicButtonUI());
        button.setBackground(Color.BLACK);
        button.setForeground(yellow);
        button.setFont(button.getFont().deriveFont(Font.BOLD));
        button.setFocusPainted(false);
        button.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(yellow),
                BorderFactory.createEmptyBorder(4, 14, 4, 14)));
        button.addActionListener(e -> new HowToDialog(frame).setVisible(true));
        return button;
    }

    private static Library load(Path booksFile, Path readersFile) throws IOException {
        BookCatalog catalog = new BookCatalog();
        catalog.addAll(BookCsvLoader.load(booksFile));
        Library library = new Library(catalog);
        library.addAllReaders(ReaderCsvLoader.load(readersFile));
        // Истории выдач в файлах нет, поэтому создаём синтетическую (для рекомендаций)
        SyntheticLoans.fill(library, HISTORY_SEED);
        return library;
    }
}
