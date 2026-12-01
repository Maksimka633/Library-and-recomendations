package library.gui;

import library.loan.Library;
import library.loan.LibraryException;
import library.loan.UnpaidFineException;
import library.model.Loan;
import library.model.Reader;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Вкладка «Выдачи и штрафы»: выдать и вернуть книгу, оплатить штраф, посмотреть просрочки.
 * Дату можно ввести вручную — так просрочку видно без ожидания.
 * Если книгу просят выдать читателю с неоплаченным штрафом, показывается мем.
 */
public final class LoanPanel extends JPanel {

    private static final String[] COLUMNS = {"№", "id книги", "Книга", "Выдана", "Вернуть до",
            "Статус", "Просрочка, дн.", "Штраф, руб."};

    private final Library library;
    private final JComboBox<Reader> readerBox = new JComboBox<>();
    private final JTextField dateField = new JTextField(LocalDate.now().toString(), 9);
    private final JTextField bookField = new JTextField(5);
    private final JTextField payField = new JTextField(6);
    private final JLabel debtLabel = new JLabel(" ");
    private final JLabel statusLabel = new JLabel(" ");
    private final DefaultTableModel model = new DefaultTableModel(COLUMNS, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };

    public LoanPanel(Library library) {
        super(new BorderLayout(8, 8));
        this.library = library;
        setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        for (Reader reader : library.getReaders()) {
            readerBox.addItem(reader);
        }

        JButton refreshButton = new JButton("Обновить");
        JButton issueButton = new JButton("Выдать");
        JButton returnButton = new JButton("Вернуть");
        JButton payButton = new JButton("Оплатить");
        JButton overdueButton = new JButton("Все просроченные выдачи");
        refreshButton.addActionListener(e -> refresh());
        issueButton.addActionListener(e -> issueBook());
        returnButton.addActionListener(e -> returnBook());
        payButton.addActionListener(e -> payFine());
        overdueButton.addActionListener(e -> showOverdue());
        dateField.addActionListener(e -> refresh());
        readerBox.addActionListener(e -> refresh());

        JPanel row1 = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 4));
        row1.add(new JLabel("Читатель:"));
        row1.add(readerBox);
        row1.add(new JLabel("Дата (ГГГГ-ММ-ДД):"));
        row1.add(dateField);
        row1.add(refreshButton);

        JPanel row2 = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 4));
        row2.add(new JLabel("id книги:"));
        row2.add(bookField);
        row2.add(issueButton);
        row2.add(returnButton);
        row2.add(Box.createHorizontalStrut(20));
        row2.add(new JLabel("Сумма оплаты:"));
        row2.add(payField);
        row2.add(payButton);

        JPanel row3 = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 4));
        row3.add(debtLabel);
        row3.add(Box.createHorizontalStrut(20));
        row3.add(overdueButton);

        JPanel controls = new JPanel();
        controls.setLayout(new BoxLayout(controls, BoxLayout.Y_AXIS));
        controls.add(row1);
        controls.add(row2);
        controls.add(row3);

        JTable table = new JTable(model);
        table.setRowHeight(22);
        table.getColumnModel().getColumn(0).setMaxWidth(50);
        table.getColumnModel().getColumn(1).setMaxWidth(70);
        table.getColumnModel().getColumn(2).setPreferredWidth(320);

        add(controls, BorderLayout.NORTH);
        add(new JScrollPane(table), BorderLayout.CENTER);
        add(statusLabel, BorderLayout.SOUTH);
        refresh();
    }

    // ---------- Действия ----------

    private void issueBook() {
        attempt(() -> {
            Reader reader = selectedReader();
            Loan loan = library.issueBook(reader.getId(), readInt(bookField, "id книги"), readDate());
            statusLabel.setText("Выдано: " + loan);
        });
    }

    private void returnBook() {
        attempt(() -> {
            LocalDate date = readDate();
            Loan loan = library.returnBook(readInt(bookField, "id книги"), date);
            long days = loan.getOverdueDays(date);
            String fine = days > 0
                    ? ". Просрочка " + days + " дн., штраф " + library.getPolicy().fineFor(loan, date) + " руб."
                    : "";
            statusLabel.setText("Возвращено: " + loan + fine);
        });
    }

    private void payFine() {
        attempt(() -> {
            Reader reader = selectedReader();
            long amount = readInt(payField, "сумма оплаты");
            long left = library.payFine(reader.getId(), amount, readDate());
            statusLabel.setText("Оплачено. Остаток долга: " + left + " руб.");
        });
    }

    private void showOverdue() {
        attempt(() -> {
            LocalDate date = readDate();
            StringBuilder text = new StringBuilder();
            for (Loan loan : library.getOverdueLoans(date)) {
                text.append(loan).append(", просрочка ").append(loan.getOverdueDays(date))
                        .append(" дн., штраф ").append(library.getPolicy().fineFor(loan, date)).append(" руб.\n");
            }
            if (text.length() == 0) {
                text.append("Просроченных выдач нет.");
            }
            JTextArea area = new JTextArea(text.toString(), 10, 70);
            area.setEditable(false);
            JOptionPane.showMessageDialog(this, new JScrollPane(area),
                    "Просроченные выдачи на " + date, JOptionPane.INFORMATION_MESSAGE);
        });
    }

    /** Выполняет действие; отказ в выдаче из-за штрафа показывает мемом, остальные ошибки — окном. */
    private void attempt(Runnable action) {
        try {
            action.run();
        } catch (UnpaidFineException e) {
            statusLabel.setText(e.getMessage());
            FineMeme.show(this, e.getMessage(), e.getDebt());
        } catch (LibraryException | IllegalArgumentException e) {
            statusLabel.setText(" ");
            JOptionPane.showMessageDialog(this, e.getMessage(), "Ошибка", JOptionPane.ERROR_MESSAGE);
        }
        refresh();
    }

    // ---------- Таблица и долг ----------

    private void refresh() {
        Reader reader = (Reader) readerBox.getSelectedItem();
        if (reader == null) {
            return;
        }
        LocalDate date;
        try {
            date = readDate();
        } catch (IllegalArgumentException e) {
            debtLabel.setForeground(Color.RED);
            debtLabel.setText("Дата должна быть в формате ГГГГ-ММ-ДД");
            return;
        }

        model.setRowCount(0);
        List<Loan> loans = new ArrayList<>(library.getLoansOf(reader.getId()));
        Collections.reverse(loans); // новые выдачи сверху
        for (Loan loan : loans) {
            model.addRow(new Object[]{loan.getId(), loan.getBook().getId(), loan.getBook().getTitle(),
                    loan.getIssueDate(), loan.getDueDate(), loan.getStatus(date).getTitle(),
                    loan.getOverdueDays(date), library.getPolicy().fineFor(loan, date)});
        }

        long debt = library.getDebt(reader.getId(), date);
        debtLabel.setForeground(debt > 0 ? Color.RED : Color.DARK_GRAY);
        debtLabel.setText("Долг: " + debt + " руб.");
        payField.setText(debt > 0 ? String.valueOf(debt) : "");
    }

    // ---------- Ввод ----------

    private Reader selectedReader() {
        Reader reader = (Reader) readerBox.getSelectedItem();
        if (reader == null) {
            throw new IllegalArgumentException("Не выбран читатель");
        }
        return reader;
    }

    private static int readInt(JTextField field, String what) {
        try {
            return Integer.parseInt(field.getText().trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Нужно целое число (" + what + "): " + field.getText());
        }
    }

    private LocalDate readDate() {
        String text = dateField.getText().trim();
        if (text.isEmpty()) {
            return LocalDate.now();
        }
        try {
            return LocalDate.parse(text);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Дата должна быть в формате ГГГГ-ММ-ДД: " + text);
        }
    }
}
