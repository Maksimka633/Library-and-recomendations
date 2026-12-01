package library.gui;

import library.loan.Library;
import library.model.Book;
import library.model.Reader;
import library.recommend.HitRateEvaluator;
import library.recommend.Recommender;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.util.List;
import java.util.Locale;

/**
 * Вкладка «Рекомендации»: что читал читатель, что ему советует система
 * и что посоветовал бы базовый вариант «самые популярные». Внизу — Hit rate@5.
 */
public final class RecommendPanel extends JPanel {

    // Те же значения, что в консольном Main, чтобы цифры совпадали
    private static final int EVALUATION_SPLITS = 20;
    private static final long SEED = 42;

    private final Library library;
    private final JComboBox<Reader> readerBox = new JComboBox<>();
    private final JList<Book> readList = new JList<>();
    private final JList<Book> recommendedList = new JList<>();
    private final JList<Book> popularList = new JList<>();
    private final JLabel hitRateLabel = new JLabel(" ");

    public RecommendPanel(Library library) {
        super(new BorderLayout(8, 8));
        this.library = library;
        setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        for (Reader reader : library.getReaders()) {
            readerBox.addItem(reader);
        }
        JButton refreshButton = new JButton("Обновить");
        refreshButton.addActionListener(e -> refresh());
        readerBox.addActionListener(e -> refresh());

        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 4));
        top.add(new JLabel("Читатель:"));
        top.add(readerBox);
        top.add(refreshButton);

        JPanel lists = new JPanel(new GridBagLayout());
        addList(lists, readList, "Уже брал(а)", 0, 2);
        addList(lists, recommendedList, "Рекомендации (по сходству читателей)", 1, 1);
        addList(lists, popularList, "Для сравнения: самые популярные", 2, 1);

        JButton hitRateButton = new JButton("Посчитать Hit rate@" + HitRateEvaluator.K);
        hitRateButton.addActionListener(e -> calculateHitRate());
        JPanel bottom = new JPanel(new BorderLayout(8, 4));
        bottom.add(hitRateButton, BorderLayout.WEST);
        bottom.add(hitRateLabel, BorderLayout.CENTER);

        add(top, BorderLayout.NORTH);
        add(lists, BorderLayout.CENTER);
        add(bottom, BorderLayout.SOUTH);
        refresh();
    }

    /** Строит рекомендации заново по текущей истории выдач. */
    public void refresh() {
        Reader reader = (Reader) readerBox.getSelectedItem();
        if (reader == null) {
            return;
        }
        Recommender recommender = new Recommender(library.getReaders(),
                library.getCatalog().getAll(), library.getAllLoans());
        readList.setListData(toArray(recommender.readBy(reader.getId())));
        recommendedList.setListData(toArray(recommender.recommend(reader.getId(), HitRateEvaluator.K)));
        popularList.setListData(toArray(recommender.popular(reader.getId(), HitRateEvaluator.K)));
    }

    private void calculateHitRate() {
        HitRateEvaluator.Result result = HitRateEvaluator.evaluate(library, EVALUATION_SPLITS, SEED);
        hitRateLabel.setText(String.format(Locale.ROOT,
                "<html>У каждого читателя скрыто %d%% книг, разбиений: %d, проверок: %d.<br>"
                        + "По сходству читателей: <b>%.3f</b> &nbsp;&nbsp; «Самые популярные»: <b>%.3f</b></html>",
                (int) (HitRateEvaluator.HIDE_SHARE * 100), EVALUATION_SPLITS, result.readersTested(),
                result.recommenderRate(), result.popularRate()));
    }

    private static void addList(JPanel panel, JList<Book> list, String title, int row, double weight) {
        JScrollPane scroll = new JScrollPane(list);
        scroll.setBorder(BorderFactory.createTitledBorder(title));
        GridBagConstraints c = new GridBagConstraints();
        c.gridx = 0;
        c.gridy = row;
        c.weightx = 1;
        c.weighty = weight;
        c.fill = GridBagConstraints.BOTH;
        panel.add(scroll, c);
    }

    private static Book[] toArray(List<Book> books) {
        return books.toArray(new Book[0]);
    }
}
