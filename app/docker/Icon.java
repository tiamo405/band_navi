import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/** The main app's icon, the same location pin as Save-Icon 'main' in build.ps1. */
public class Icon {
    public static void main(String[] args) throws Exception {
        Color blue = new Color(0, 90, 220);
        BufferedImage b = new BufferedImage(192, 192, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = b.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(blue);
        g.fillRect(0, 0, 192, 192);
        g.setColor(Color.WHITE);
        g.fillOval(44, 22, 104, 104);
        g.fillPolygon(new Polygon(new int[] {52, 140, 96}, new int[] {98, 98, 174}, 3));
        g.setColor(blue);
        g.fillOval(74, 52, 44, 44);
        ImageIO.write(b, "png", new File(args[0]));
    }
}
