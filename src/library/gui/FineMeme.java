package library.gui;

import javax.imageio.ImageIO;
import javax.swing.ImageIcon;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.font.GlyphVector;
import java.awt.geom.AffineTransform;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.Random;

/**
 * Мем, который показывается, когда читатель просит книгу, а у него не оплачен штраф.
 * <p>
 * Если рядом с программой лежит {@code data/meme.png} (или {@code data/meme.jpg}),
 * показывается эта картинка. Если файла нет, картинка рисуется кодом.
 */
public final class FineMeme {

    private static final String[] CUSTOM_FILES = {"data/meme.png", "data/meme.jpg"};
    private static final int W = 480;
    private static final int H = 360;

    private FineMeme() {
    }

    /**
     * @param message причина отказа (текст исключения)
     * @param debt    долг читателя, руб.
     */
    public static void show(Component parent, String message, long debt) {
        JOptionPane.showMessageDialog(parent, buildContent(message, debt),
                "Книгу не выдать", JOptionPane.PLAIN_MESSAGE);
    }

    /** Картинка и подпись под ней. */
    static JPanel buildContent(String message, long debt) {
        JLabel picture = new JLabel(new ImageIcon(createImage(debt)));
        JLabel text = new JLabel("<html><div style='width:440px'>" + escape(message)
                + "<br>Оплатите штраф на вкладке «Выдачи и штрафы» — и книгу выдадут.</div></html>");
        JPanel panel = new JPanel(new BorderLayout(0, 8));
        panel.add(picture, BorderLayout.CENTER);
        panel.add(text, BorderLayout.SOUTH);
        return panel;
    }

    /** Своя картинка из data/, если она есть, иначе нарисованная. */
    static BufferedImage createImage(long debt) {
        for (String name : CUSTOM_FILES) {
            File file = new File(name);
            if (file.isFile()) {
                try {
                    BufferedImage image = ImageIO.read(file);
                    if (image != null) {
                        return fit(image);
                    }
                } catch (IOException e) {
                    // файл не читается — рисуем свою картинку
                }
            }
        }
        return draw(debt);
    }

    /** Уменьшает (или увеличивает) картинку так, чтобы она влезла в W x H. */
    private static BufferedImage fit(BufferedImage source) {
        double k = Math.min((double) W / source.getWidth(), (double) H / source.getHeight());
        int w = Math.max(1, (int) (source.getWidth() * k));
        int h = Math.max(1, (int) (source.getHeight() * k));
        BufferedImage result = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = result.createGraphics();
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, w, h);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(source, 0, 0, w, h, null);
        g.dispose();
        return result;
    }

    // ---------- Нарисованный мем ----------

    private static BufferedImage draw(long debt) {
        BufferedImage image = new BufferedImage(W, H, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        g.setColor(new Color(0xF2E8CF));
        g.fillRect(0, 0, W, H);
        drawBooks(g);
        drawLibrarian(g);

        // Стол
        g.setColor(new Color(0x8B5A2B));
        g.fillRect(0, 262, W, H - 262);
        g.setColor(new Color(0xA9743C));
        g.fillRect(0, 262, W, 8);

        drawReceipt(g, debt);
        drawMemeText(g, "ХОЧЕШЬ КНИГУ?", 50);
        drawMemeText(g, "СНАЧАЛА ОПЛАТИ ШТРАФ", 350);
        g.dispose();
        return image;
    }

    private static void drawBooks(Graphics2D g) {
        Color[] palette = {new Color(0xB5483A), new Color(0x3E6B8A), new Color(0x5E8C4F),
                new Color(0xC9963A), new Color(0x7A4E8C), new Color(0x2F4858)};
        Random random = new Random(7);
        for (int shelfY : new int[]{70, 140, 210}) {
            int x = 0;
            while (x < W) {
                int w = 12 + random.nextInt(12);
                int h = 36 + random.nextInt(18);
                g.setColor(palette[random.nextInt(palette.length)]);
                g.fillRect(x, shelfY + 54 - h, w, h);
                g.setColor(new Color(0, 0, 0, 70));
                g.drawRect(x, shelfY + 54 - h, w, h);
                x += w;
            }
            g.setColor(new Color(0x6B4423));
            g.fillRect(0, shelfY + 54, W, 8);
        }
    }

    private static void drawLibrarian(Graphics2D g) {
        Color skin = new Color(0xFFDCB8);
        Color cardigan = new Color(0x6B4C9A);
        g.setStroke(new BasicStroke(3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));

        // Поднятая рука «стоп»: рукав, ладонь, пальцы
        g.setColor(cardigan);
        g.setStroke(new BasicStroke(32f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.drawLine(310, 262, 379, 230);
        g.setStroke(new BasicStroke(3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        int[] fingerHeights = {38, 46, 48, 40};
        for (int i = 0; i < 4; i++) {
            int x = 350 + i * 15;
            outlined(g, new java.awt.geom.RoundRectangle2D.Double(x, 196 - fingerHeights[i], 13,
                    fingerHeights[i] + 14, 12, 12), skin);
        }
        outlined(g, new java.awt.geom.RoundRectangle2D.Double(346, 188, 66, 50, 24, 24), skin);
        outlined(g, new java.awt.geom.RoundRectangle2D.Double(330, 206, 24, 14, 12, 12), skin);

        // Кардиган, блузка, шея
        outlined(g, new java.awt.geom.RoundRectangle2D.Double(150, 238, 180, 120, 60, 60), cardigan);
        g.setColor(Color.WHITE);
        g.fillPolygon(new int[]{214, 266, 240}, new int[]{240, 240, 282}, 3);
        g.setColor(skin);
        g.fillRect(228, 218, 24, 24);

        // Волосы, пучок, лицо
        outlined(g, new java.awt.geom.Ellipse2D.Double(218, 76, 44, 44), new Color(0x555555));
        outlined(g, new java.awt.geom.Ellipse2D.Double(170, 98, 140, 138), new Color(0x555555));
        outlined(g, new java.awt.geom.Ellipse2D.Double(178, 118, 124, 116), skin);

        // Очки, злые брови, глаза, недовольный рот
        g.setColor(Color.BLACK);
        g.setStroke(new BasicStroke(4f));
        g.drawOval(197, 160, 34, 34);
        g.drawOval(249, 160, 34, 34);
        g.drawLine(231, 176, 249, 176);
        g.fillOval(210, 172, 9, 9);
        g.fillOval(262, 172, 9, 9);
        g.setStroke(new BasicStroke(7f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.drawLine(196, 152, 230, 166);
        g.drawLine(284, 152, 250, 166);
        g.setStroke(new BasicStroke(4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.drawArc(222, 208, 36, 22, 20, 140);
    }

    /** Квитанция со штампом на столе. */
    private static void drawReceipt(Graphics2D g, long debt) {
        AffineTransform saved = g.getTransform();
        g.rotate(Math.toRadians(-6), 120, 292);
        g.setColor(Color.WHITE);
        g.fillRect(30, 272, 190, 44);
        g.setColor(new Color(0xC62828));
        g.setStroke(new BasicStroke(3f));
        g.drawRect(35, 277, 180, 34);
        g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 18));
        String text = "ШТРАФ: " + debt + " руб.";
        FontMetrics m = g.getFontMetrics();
        g.drawString(text, 125 - m.stringWidth(text) / 2, 300);
        g.setTransform(saved);
    }

    /** Белый текст с чёрной обводкой, по центру, как в обычных мемах. */
    private static void drawMemeText(Graphics2D g, String text, int baselineY) {
        Font base = new Font("Impact", Font.PLAIN, 40);
        if (!"Impact".equals(base.getFamily())) {
            base = new Font(Font.SANS_SERIF, Font.BOLD, 40); // на машине нет Impact
        }
        Font font = base;
        for (int size = 40; size > 16; size -= 2) {
            font = base.deriveFont((float) size);
            if (g.getFontMetrics(font).stringWidth(text) <= W - 24) {
                break;
            }
        }
        GlyphVector glyphs = font.createGlyphVector(g.getFontRenderContext(), text);
        Rectangle2D bounds = glyphs.getVisualBounds();
        Shape shape = glyphs.getOutline((float) ((W - bounds.getWidth()) / 2 - bounds.getX()), baselineY);
        g.setStroke(new BasicStroke(6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(Color.BLACK);
        g.draw(shape);
        g.setColor(Color.WHITE);
        g.fill(shape);
    }

    private static void outlined(Graphics2D g, Shape shape, Color fill) {
        g.setColor(fill);
        g.fill(shape);
        g.setColor(Color.BLACK);
        g.setStroke(new BasicStroke(3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(shape);
    }

    private static String escape(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
