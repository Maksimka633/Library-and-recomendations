package library.gui;

import javax.imageio.ImageIO;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import javax.swing.JPanel;
import javax.swing.Timer;
import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.font.GlyphVector;
import java.awt.geom.AffineTransform;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.io.File;
import java.io.IOException;
import java.util.Locale;
import java.util.Random;

/**
 * Заставка «Как пользоваться» в духе Звёздных войн.
 * <p>
 * По времени: синяя надпись в тишине, затем логотип улетает вдаль под фанфары,
 * затем бегущий жёлтый текст, а когда он уходит в космос — плавно проявляется картинка.
 * Музыка берётся из data/crawl.wav, картинка из data/finale.jpg. Если файла нет,
 * заставка работает без музыки или без картинки.
 * <p>
 * Java Sound не умеет играть mp3, поэтому музыка лежит в формате wav.
 */
final class CrawlPanel extends JPanel {

    static final int W = 1100;
    static final int H = 620;

    private static final String MUSIC_FILE = "data/crawl.wav";
    private static final String FINALE_FILE = "data/finale.jpg";

    // Таймлайн, секунды от открытия окна
    private static final double BLUE_IN_START = 0.6;
    private static final double BLUE_IN_END = 1.8;
    private static final double BLUE_OUT_START = 5.0;
    private static final double BLUE_END = 6.2;
    private static final double LOGO_START = 6.8;      // здесь же включается музыка
    private static final double LOGO_SECONDS = 11;
    private static final double CRAWL_START = LOGO_START + 12;
    /** Сколько идёт бегущий текст; скорость подбирается под эту длительность. */
    private static final double CRAWL_SECONDS = 80;
    private static final double FINALE_START = CRAWL_START + CRAWL_SECONDS + 0.5;
    private static final double FINALE_FADE = 4.5;

    private static final Color BLUE = new Color(0x4BD5EE);
    private static final Color YELLOW = new Color(0xFFE81F);

    private final BufferedImage back = new BufferedImage(W, H, BufferedImage.TYPE_INT_RGB);
    private final BufferedImage stars = makeStars();
    private final Font font = pickFont();
    private final CrawlText crawl = new CrawlText(font.deriveFont(36f), W, H);
    private final Shape logo = makeLogo();
    private final BufferedImage finale = loadFinale();

    private Timer timer;
    private Clip clip;
    private boolean musicStarted;
    private long startNanos;
    private double skipOffset;

    CrawlPanel() {
        setPreferredSize(new Dimension(W, H));
        setBackground(Color.BLACK);
        setFocusable(true);
    }

    // ---------- Управление ----------

    void start() {
        loadMusic();
        startNanos = System.nanoTime();
        timer = new Timer(16, e -> tick());
        timer.start();
    }

    void stop() {
        if (timer != null) {
            timer.stop();
        }
        if (clip != null) {
            clip.stop();
            clip.close();
            clip = null;
        }
    }

    /** Пропустить всё до момента, когда проявляется картинка. */
    void skip() {
        double t = elapsed();
        if (t >= FINALE_START) {
            return;
        }
        skipOffset += FINALE_START - t;
        if (clip != null) {
            clip.setMicrosecondPosition((long) ((FINALE_START - LOGO_START) * 1_000_000));
            startMusic();
        }
    }

    private double elapsed() {
        return (System.nanoTime() - startNanos) / 1e9 + skipOffset;
    }

    private void tick() {
        double t = elapsed();
        if (clip != null && !musicStarted && t >= LOGO_START) {
            startMusic();
        }
        renderFrame(t);
        repaint();
    }

    private void startMusic() {
        if (clip != null && !musicStarted) {
            clip.start();
            musicStarted = true;
        }
    }

    private void loadMusic() {
        File file = new File(MUSIC_FILE);
        if (!file.isFile()) {
            return;
        }
        try (AudioInputStream in = AudioSystem.getAudioInputStream(file)) {
            Clip c = AudioSystem.getClip();
            c.open(in);
            clip = c;
        } catch (Exception e) {
            clip = null; // нет звуковой карты или формат не поддержан: показываем без звука
        }
    }

    // ---------- Рисование кадра ----------

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        g.drawImage(back, 0, 0, null);
    }

    /** Рисует кадр для момента t (секунды) в буфер. Отдельным методом, чтобы кадры можно было проверять. */
    void renderFrame(double t) {
        Graphics2D g = back.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(stars, 0, 0, null);

        if (t < BLUE_END) {
            drawIntro(g, t);
        } else if (t < LOGO_START + LOGO_SECONDS) {
            drawLogo(g, (t - LOGO_START) / LOGO_SECONDS);
        }
        if (t >= CRAWL_START && t < FINALE_START + FINALE_FADE) { // хвост текста тает вместе с проявлением картинки
            double scroll = (t - CRAWL_START) * crawl.totalScroll() / CRAWL_SECONDS;
            int[] pixels = ((DataBufferInt) back.getRaster().getDataBuffer()).getData();
            crawl.draw(pixels, scroll);
        }
        if (t >= FINALE_START) {
            drawFinale(g, smooth((t - FINALE_START) / FINALE_FADE));
        } else {
            // Подсказка вверху: там бегущий текст никогда не бывает
            String hint = "Esc — закрыть     Пробел — пропустить";
            g.setFont(font.deriveFont(Font.PLAIN, 13f));
            g.setColor(new Color(0x6A6A6A));
            g.drawString(hint, W - g.getFontMetrics().stringWidth(hint) - 16, 24);
        }
        g.dispose();
    }

    BufferedImage frame() {
        return back;
    }

    /** Синяя надпись: плавно появляется и гаснет. */
    private void drawIntro(Graphics2D g, double t) {
        double alpha = Math.min(ramp(t, BLUE_IN_START, BLUE_IN_END), 1 - ramp(t, BLUE_OUT_START, BLUE_END));
        if (alpha <= 0) {
            return;
        }
        g.setFont(font.deriveFont(Font.PLAIN, 32f));
        g.setColor(new Color(BLUE.getRed(), BLUE.getGreen(), BLUE.getBlue(), (int) (alpha * 255)));
        FontMetrics m = g.getFontMetrics();
        int y = H / 2 - 10;
        for (String line : HowToText.INTRO) {
            g.drawString(line, (W - m.stringWidth(line)) / 2, y);
            y += 48;
        }
    }

    /** Логотип быстро уменьшается к центру экрана, как в начале фильма. */
    private void drawLogo(Graphics2D g, double u) {
        double scale = Math.exp(-4.5 * u);
        double alpha = 1 - ramp(u, 0.8, 1.0);
        if (alpha <= 0) {
            return;
        }
        AffineTransform saved = g.getTransform();
        g.translate(W / 2.0, H * 0.46);
        g.scale(scale, scale);
        g.setColor(new Color(YELLOW.getRed(), YELLOW.getGreen(), YELLOW.getBlue(), (int) (alpha * 255)));
        g.fill(logo);
        g.setTransform(saved);
    }

    private void drawFinale(Graphics2D g, double alpha) {
        g.setComposite(AlphaComposite.SrcOver.derive((float) alpha));
        if (finale != null) {
            double k = Math.min((double) W / finale.getWidth(), (double) H / finale.getHeight());
            int w = (int) (finale.getWidth() * k);
            int h = (int) (finale.getHeight() * k);
            g.drawImage(finale, (W - w) / 2, (H - h) / 2, w, h, null);
        } else {
            g.setFont(font.deriveFont(Font.BOLD, 46f));
            g.setColor(YELLOW);
            String text = "ДА ПРИБУДЕТ С ВАМИ СИЛА";
            g.drawString(text, (W - g.getFontMetrics().stringWidth(text)) / 2, H / 2);
        }
        g.setComposite(AlphaComposite.SrcOver);
    }

    // ---------- Заготовки ----------

    private static BufferedImage makeStars() {
        BufferedImage image = new BufferedImage(W, H, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        g.setColor(new Color(0x00000A));
        g.fillRect(0, 0, W, H);
        Random random = new Random(11);
        for (int i = 0; i < 450; i++) {
            int v = 90 + random.nextInt(166);
            g.setColor(new Color(v, v, Math.min(255, v + 20)));
            int size = random.nextInt(14) == 0 ? 2 : 1;
            g.fillRect(random.nextInt(W), random.nextInt(H), size, size);
        }
        g.dispose();
        return image;
    }

    /** Две строки логотипа, вписанные по ширине и центрированные вокруг точки (0, 0). */
    private Shape makeLogo() {
        BufferedImage scratch = new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = scratch.createGraphics();
        Font big = font.deriveFont(Font.BOLD, 100f);
        double width100 = g.getFontMetrics(big).stringWidth(HowToText.LOGO_BIG);
        big = big.deriveFont((float) (100 * 0.9 * W / width100));
        Font small = big.deriveFont(big.getSize2D() * 0.42f);

        Path2D.Double path = new Path2D.Double();
        addCentered(path, g, big, HowToText.LOGO_BIG, -big.getSize2D() * 0.05);
        addCentered(path, g, small, HowToText.LOGO_SMALL, small.getSize2D() * 1.15);
        g.dispose();
        return path;
    }

    private static void addCentered(Path2D.Double path, Graphics2D g, Font font, String text, double baseline) {
        GlyphVector glyphs = font.createGlyphVector(g.getFontRenderContext(), text);
        Rectangle2D bounds = glyphs.getVisualBounds();
        path.append(glyphs.getOutline((float) (-bounds.getWidth() / 2 - bounds.getX()), (float) baseline), false);
    }

    private static BufferedImage loadFinale() {
        File file = new File(FINALE_FILE);
        if (file.isFile()) {
            try {
                return ImageIO.read(file);
            } catch (IOException e) {
                // нет картинки — вместо неё покажем надпись
            }
        }
        return null;
    }

    /** Жирный рубленый шрифт, который умеет кириллицу: ближайший к «News Gothic» из имеющихся. */
    private static Font pickFont() {
        String cyrillic = "АБВГДЕЁЖЗИЙКЛМНОПРСТУФХЦЧШЩЪЫЬЭЮЯабвгдеёжзийклмнопрстуфхцчшщъыьэюя";
        String[] names = {"Franklin Gothic Demi", "Franklin Gothic Medium", "News Gothic MT",
                "Arial", "Helvetica", "DejaVu Sans"};
        for (String name : names) {
            Font f = new Font(name, Font.BOLD, 40);
            if (f.getFamily(Locale.ROOT).equalsIgnoreCase(name) && f.canDisplayUpTo(cyrillic) == -1) {
                return f;
            }
        }
        return new Font(Font.SANS_SERIF, Font.BOLD, 40);
    }

    // ---------- Математика времени ----------

    /** 0 до a, плавно растёт до 1 к моменту b. */
    private static double ramp(double x, double a, double b) {
        return Math.max(0, Math.min(1, (x - a) / (b - a)));
    }

    private static double smooth(double x) {
        double c = Math.max(0, Math.min(1, x));
        return c * c * (3 - 2 * c);
    }
}
