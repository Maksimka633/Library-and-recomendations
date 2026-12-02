package library.gui;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferByte;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Бегущий текст «как в Звёздных войнах»: жёлтый, по ширине, уходит вдаль под наклоном.
 * <p>
 * Сначала весь текст один раз рисуется в длинную картинку (только яркость букв).
 * Потом для каждой строки экрана считается, какой кусок картинки там виден:
 * чем строка выше, тем дальше она «от зрителя» — уже и сильнее сжата по вертикали.
 * Сжатые участки усредняются по площади (через суммы по столбцам),
 * поэтому далёкий текст не рябит.
 */
final class CrawlText {

    /** Ширина картинки с текстом, px. */
    static final int TEXT_W = 800;

    private static final int MAX_ROWS = 6000;
    private static final Locale RU = Locale.forLanguageTag("ru");
    private static final double LINE_HEIGHT = 1.45;

    // Геометрия «наклонной плоскости»; доли высоты и ширины экрана
    private static final double HORIZON = 0.03;     // где сходится перспектива
    private static final double NEAR_WIDTH = 0.82;  // ширина текста у нижнего края экрана
    private static final double SQUASH = 1.1;       // строк текста на 1 px экрана у нижнего края
    private static final double FADE_FAR = 0.26;    // выше этой доли пути к горизонту текста нет
    private static final double FADE_NEAR = 0.48;   // ниже неё текст полностью яркий

    private static final int YELLOW_R = 0xFF;
    private static final int YELLOW_G = 0xE8;
    private static final int YELLOW_B = 0x1F;

    private final int width;
    private final int height;
    private final int rows;
    private final int[] sums; // (rows + 1) * TEXT_W: суммы яркости по столбцам сверху вниз

    private final double horizonY;
    private final double nearP;   // расстояние от горизонта до нижнего края
    private final double nearScale;
    private final double squash;

    private final double[] colSum = new double[TEXT_W + 1];
    private final double[] colDiff = new double[TEXT_W];

    CrawlText(Font base, int width, int height) {
        this.width = width;
        this.height = height;
        this.horizonY = HORIZON * height;
        this.nearP = height - horizonY;
        this.nearScale = NEAR_WIDTH * width / TEXT_W;
        this.squash = SQUASH * nearP;

        BufferedImage image = new BufferedImage(TEXT_W, MAX_ROWS, BufferedImage.TYPE_BYTE_GRAY);
        this.rows = layout(image, base);
        byte[] gray = ((DataBufferByte) image.getRaster().getDataBuffer()).getData();
        sums = new int[(rows + 1) * TEXT_W];
        for (int r = 0; r < rows; r++) {
            for (int x = 0; x < TEXT_W; x++) {
                sums[(r + 1) * TEXT_W + x] = sums[r * TEXT_W + x] + (gray[r * TEXT_W + x] & 0xFF);
            }
        }
    }

    /**
     * Сколько строк текста нужно «промотать», чтобы последняя строка почти растворилась.
     * Делим на нужную длительность и получаем скорость.
     */
    double totalScroll() {
        double lastVisible = FADE_FAR + 0.5 * (FADE_NEAR - FADE_FAR);
        return rows + squash * (1 / lastVisible - 1);
    }

    /** Накладывает текст на кадр. {@code scroll} — на сколько строк текста уже промотано. */
    void draw(int[] pixels, double scroll) {
        double halfText = TEXT_W / 2.0;
        double centerX = width / 2.0;
        int firstRow = (int) Math.ceil(horizonY + FADE_FAR * nearP);

        for (int y = firstRow; y < height; y++) {
            double f = (y + 0.5 - horizonY) / nearP;
            double fade = smooth((f - FADE_FAR) / (FADE_NEAR - FADE_FAR));
            if (fade <= 0) {
                continue;
            }
            // Какие строки текста видны между верхним и нижним краем этой строки экрана
            double r1 = scroll - squash * (nearP / (y - horizonY) - 1);
            double r2 = scroll - squash * (nearP / (y + 1 - horizonY) - 1);
            if (r2 <= 0 || r1 >= rows) {
                continue;
            }
            fillColumnSums(Math.max(r1, 0), Math.min(r2, rows));

            double scale = nearScale * f;
            double half = halfText * scale;
            int xFrom = Math.max(0, (int) Math.ceil(centerX - half));
            int xTo = Math.min(width - 1, (int) Math.floor(centerX + half) - 1);
            double texPerPixel = 1 / scale;
            double area = texPerPixel * (r2 - r1) * 255.0;

            for (int x = xFrom; x <= xTo; x++) {
                double t1 = halfText + (x - centerX) * texPerPixel;
                double coverage = (integral(t1 + texPerPixel) - integral(t1)) / area;
                int alpha = (int) (coverage * fade * 256);
                if (alpha > 0) {
                    if (alpha > 256) {
                        alpha = 256;
                    }
                    int i = y * width + x;
                    pixels[i] = blend(pixels[i], alpha);
                }
            }
        }
    }

    /** colDiff[x] — сумма яркости столбца x между строками a и b текста; colSum — накопленная. */
    private void fillColumnSums(double a, double b) {
        int ia = (int) a;
        int ib = (int) b;
        double fa = a - ia;
        double fb = b - ib;
        int baseA = ia * TEXT_W;
        int baseB = ib * TEXT_W;
        int nextA = Math.min(ia + 1, rows) * TEXT_W;
        int nextB = Math.min(ib + 1, rows) * TEXT_W;
        double acc = 0;
        colSum[0] = 0;
        for (int x = 0; x < TEXT_W; x++) {
            double va = sums[baseA + x] + fa * (sums[nextA + x] - sums[baseA + x]);
            double vb = sums[baseB + x] + fb * (sums[nextB + x] - sums[baseB + x]);
            double d = vb - va;
            colDiff[x] = d;
            acc += d;
            colSum[x + 1] = acc;
        }
    }

    private double integral(double x) {
        if (x <= 0) {
            return 0;
        }
        int i = (int) x;
        if (i >= TEXT_W) {
            return colSum[TEXT_W];
        }
        return colSum[i] + (x - i) * colDiff[i];
    }

    private static int blend(int dst, int alpha) {
        int inv = 256 - alpha;
        int r = (((dst >> 16) & 0xFF) * inv + YELLOW_R * alpha) >> 8;
        int g = (((dst >> 8) & 0xFF) * inv + YELLOW_G * alpha) >> 8;
        int b = ((dst & 0xFF) * inv + YELLOW_B * alpha) >> 8;
        return (r << 16) | (g << 8) | b;
    }

    private static double smooth(double x) {
        if (x <= 0) {
            return 0;
        }
        if (x >= 1) {
            return 1;
        }
        return x * x * (3 - 2 * x);
    }

    // ---------- Вёрстка текста ----------

    /** Рисует весь текст белым по чёрному, возвращает число занятых строк. */
    private static int layout(BufferedImage image, Font base) {
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        g.setColor(Color.WHITE);

        Font small = base.deriveFont(base.getSize2D() * 0.8f);
        Font big = base.deriveFont(base.getSize2D() * 1.5f);
        double lineHeight = base.getSize2D() * LINE_HEIGHT;

        double y = 0;
        y = centered(g, small, HowToText.EPISODE, y);
        for (String line : HowToText.TITLE) {
            y = centered(g, big, line, y);
        }
        y += lineHeight * 0.8;
        for (String paragraph : HowToText.PARAGRAPHS) {
            y = justified(g, base, paragraph, y);
            y += lineHeight * 0.7;
        }
        g.dispose();
        return Math.min(MAX_ROWS, (int) Math.ceil(y));
    }

    private static double centered(Graphics2D g, Font font, String text, double y) {
        FontMetrics m = g.getFontMetrics(font);
        g.setFont(font);
        String upper = text.toUpperCase(RU);
        g.drawString(upper, (float) ((TEXT_W - m.stringWidth(upper)) / 2.0), (float) (y + m.getAscent()));
        return y + font.getSize2D() * LINE_HEIGHT;
    }

    /** Абзац по ширине: пробелы растягиваются, последняя строка — по левому краю. */
    private static double justified(Graphics2D g, Font font, String text, double y) {
        FontMetrics m = g.getFontMetrics(font);
        g.setFont(font);
        double space = m.stringWidth(" ");
        double indent = font.getSize2D() * 1.6;
        String[] words = text.toUpperCase(RU).split(" ");

        List<String> line = new ArrayList<>();
        double wordsWidth = 0;
        boolean first = true;
        for (String word : words) {
            double w = m.stringWidth(word);
            double available = TEXT_W - (first ? indent : 0);
            double needed = wordsWidth + w + space * line.size();
            if (!line.isEmpty() && needed > available) {
                drawLine(g, m, line, wordsWidth, available, first ? indent : 0, y, true);
                y += font.getSize2D() * LINE_HEIGHT;
                line.clear();
                wordsWidth = 0;
                first = false;
            }
            line.add(word);
            wordsWidth += w;
        }
        if (!line.isEmpty()) {
            drawLine(g, m, line, wordsWidth, TEXT_W - (first ? indent : 0), first ? indent : 0, y, false);
            y += font.getSize2D() * LINE_HEIGHT;
        }
        return y;
    }

    private static void drawLine(Graphics2D g, FontMetrics m, List<String> words, double wordsWidth,
                                 double available, double x0, double y, boolean stretch) {
        double gap = m.stringWidth(" ");
        if (stretch && words.size() > 1) {
            gap = (available - wordsWidth) / (words.size() - 1);
        }
        double x = x0;
        for (String word : words) {
            g.drawString(word, (float) x, (float) (y + m.getAscent()));
            x += m.stringWidth(word) + gap;
        }
    }
}
