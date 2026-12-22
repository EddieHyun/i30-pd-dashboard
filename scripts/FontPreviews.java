import com.veloster.vehicle.BundledFonts;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.font.TextLayout;
import java.awt.image.BufferedImage;
import java.awt.image.IndexColorModel;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.ImageIO;

/**
 * The bundled fonts' previews (설정 → 글꼴) as small alpha masks in the APK (from upstream ee728de7): the pane shows one
 * without opening the 1~14 MB font (Android 4.2 keeps an opened typeface in its native cache), and a pack font shows
 * before its pack is on the head unit. From the repository root with JDK 17:
 *   javac -encoding UTF-8 -sourcepath shared/src -d build/font-previews scripts/FontPreviews.java
 *   java -Djava.awt.headless=true -cp build/font-previews FontPreviews
 * Keep SAMPLE, SIZE and the baselines with PitRenderer.FONT_SAMPLE and drawFontPane (the image sits at FP_L+6, TOP+26).
 */
public final class FontPreviews {
    private static final String[] SAMPLE = {"가나다라 i30 PD 계기판", "목적지까지 12.4 km", "서울특별시 강남구 테헤란로 152", "ABCDEFG abcdefg 0123456789"};
    private static final int[] SIZE = {26, 21, 16, 16}, BASELINE = {32, 80, 123, 161};
    private static final int W = 300, H = 184, X = 4, WIDTH = 286;   // WIDTH: drawFontPane's pw

    private static Font face(String file) throws Exception {
        Path p = Path.of("apps/dashboard/assets", BundledFonts.DIR, file);
        if (!Files.exists(p)) p = Path.of("fontpack/fonts", file);   // a pack font (scripts/fontpack.py)
        return Font.createFont(Font.TRUETYPE_FONT, p.toFile());
    }

    private static BufferedImage preview(BundledFonts.Font family) throws Exception {
        Font regular = face(family.regular), bold = family.bold == null ? regular.deriveFont(Font.BOLD) : face(family.bold);
        BufferedImage mask = new BufferedImage(W, H, BufferedImage.TYPE_BYTE_GRAY);
        Graphics2D g = mask.createGraphics();
        try {
            g.setColor(Color.WHITE);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
            for (int i = 0; i < SAMPLE.length; i++) {
                Font font = (i == 1 ? bold : regular).deriveFont((float) SIZE[i]);
                if (font.canDisplayUpTo(SAMPLE[i]) != -1) throw new IllegalArgumentException(family.name + " missing glyph in " + SAMPLE[i]);
                TextLayout line = new TextLayout(SAMPLE[i], font, g.getFontRenderContext());
                if (line.getAdvance() > WIDTH) line = new TextLayout(SAMPLE[i], font.deriveFont(SIZE[i] * WIDTH / line.getAdvance()), g.getFontRenderContext());
                Rectangle bounds = line.getPixelBounds(g.getFontRenderContext(), X, BASELINE[i]);
                if (!new Rectangle(0, 0, W, H).contains(bounds)) throw new IllegalArgumentException(family.name + " clipped line " + i + " " + bounds);
                line.draw(g, X, BASELINE[i]);
            }
        } finally { g.dispose(); }
        int[] colors = new int[256];   // coverage as alpha; the pane gives the colour (extractAlpha)
        for (int i = 0; i < colors.length; i++) colors[i] = (i << 24) | 0xffffff;
        return new BufferedImage(new IndexColorModel(8, 256, colors, 0, true, 0, mask.getRaster().getTransferType()), mask.getRaster(), false, null);
    }

    public static void main(String[] args) throws Exception {
        Path out = Files.createDirectories(Path.of("apps/dashboard/assets/font-previews"));
        for (BundledFonts.Font family : BundledFonts.FONTS) ImageIO.write(preview(family), "png", out.resolve(family.regular + ".png").toFile());
    }
}
