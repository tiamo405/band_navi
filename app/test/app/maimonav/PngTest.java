package app.maimonav;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.nio.file.Files;
import java.nio.file.Paths;
import javax.imageio.ImageIO;

/** The small pictures for the Smart Band 10 open again, in the right colours. A file name keeps one. */
public class PngTest {
    public static void main(String[] a) throws Exception {
        for (int w : new int[] {212, 7}) {
            int h = 300;
            int[] px = new int[w * h];
            for (int i = 0; i < px.length; i++) {
                int x = i % w, y = i / w;
                // Few colours, and a run of rare shades as at the edge of a line.
                px[i] = 0xFF000000 | (x == y ? 0xFFFFFF : x > y ? 0xF0D000 : y % 50 == 0 ? x * 0x010101 : 0);
            }
            byte[] png = Png.of(px, w, h);
            if (a.length > 0) {
                Files.write(Paths.get(a[0]), png);
            }
            BufferedImage b = ImageIO.read(new ByteArrayInputStream(png));
            if (b.getWidth() != w || b.getHeight() != h) {
                throw new AssertionError("size");
            }
            int off = 0;
            for (int i = 0; i < px.length; i++) {
                int c = b.getRGB(i % w, i / w), d = 0;
                for (int s = 0; s <= 16; s += 8) {
                    d = Math.max(d, Math.abs((c >> s & 255) - (px[i] >> s & 255)));
                }
                off += d > 16 ? 1 : 0;
            }
            System.out.println(w + " x " + h + ": " + png.length + " bytes, " + off + " pixels off");
            if (off > px.length / 50) {
                throw new AssertionError("colours");
            }
        }
        System.out.println("ALL PASSED");
    }
}
