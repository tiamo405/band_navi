import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/** The small pictures the band lays over the map. Run from band/: java Pictures.java */
public class Pictures {
    public static void main(String[] args) throws Exception {
        for (int i = 0; i < 16; i++) {
            int turned = i;
            save("r" + i, 48, 48, g -> {
                g.setColor(new Color(0x661A73E8, true));
                g.fill(new Ellipse2D.Float(1, 1, 46, 46));
                g.rotate(Math.toRadians(turned * 22.5), 24, 24);
                Path2D a = new Path2D.Float();
                a.moveTo(24, 8);
                a.lineTo(36, 36);
                a.lineTo(24, 30);
                a.lineTo(12, 36);
                a.closePath();
                g.setColor(new Color(0x0B57C9));
                g.setStroke(new BasicStroke(4, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.draw(a);
                g.setColor(Color.WHITE);
                g.fill(a);
            });
        }
        save("camera", 40, 40, g -> {
            g.setColor(new Color(0x3C4043));
            g.fill(new Ellipse2D.Float(0, 0, 40, 40));
            g.translate(20, 20);
            g.setColor(Color.WHITE);
            g.fill(new Rectangle2D.Float(-11, -1, 3, 11));
            g.fill(new Rectangle2D.Float(-11, 4, 11, 3));
            g.rotate(Math.toRadians(-18));
            g.fill(new RoundRectangle2D.Float(-9, -8, 17, 10, 4, 4));
            g.fill(new Rectangle2D.Float(9, -6, 3, 6));
        });
    }

    interface Drawing {
        void on(Graphics2D g);
    }

    private static void save(String name, int w, int h, Drawing d) throws Exception {
        BufferedImage b = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = b.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        d.on(g);
        ImageIO.write(b, "png", new File("src/common/" + name + ".png"));
    }
}
