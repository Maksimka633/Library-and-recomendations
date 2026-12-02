package library.gui;

import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.KeyStroke;
import java.awt.Color;
import java.awt.Frame;
import java.awt.event.KeyEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;

/**
 * Окно «Как пользоваться»: бегущий текст в стиле Звёздных войн.
 * Esc закрывает окно, пробел пропускает сразу к финальной картинке.
 */
final class HowToDialog extends JDialog {

    HowToDialog(Frame owner) {
        super(owner, "Как пользоваться", true);
        CrawlPanel panel = new CrawlPanel();
        getContentPane().setBackground(Color.BLACK);
        add(panel);
        setResizable(false);
        pack();
        setLocationRelativeTo(owner);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);

        getRootPane().registerKeyboardAction(e -> dispose(),
                KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), JComponent.WHEN_IN_FOCUSED_WINDOW);
        getRootPane().registerKeyboardAction(e -> panel.skip(),
                KeyStroke.getKeyStroke(KeyEvent.VK_SPACE, 0), JComponent.WHEN_IN_FOCUSED_WINDOW);
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowOpened(WindowEvent e) {
                panel.start();
            }

            @Override
            public void windowClosed(WindowEvent e) {
                panel.stop();
            }
        });
    }
}
