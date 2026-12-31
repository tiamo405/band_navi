package app.maimonav;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PathMeasure;
import android.graphics.RectF;

import java.io.IOException;
import java.util.List;

/**
 * The whole screen of the Smart Band 10, in the look of a phone's map: light, the way in blue, the
 * instruction on a dark panel below. The app on the band shows this picture, moves the rider over it and
 * writes the distance and the speed: where they go is also in band/src/pages/index/index.ux. Roads (c)
 * OpenStreetMap contributors.
 */
final class BandPicture {
    static final int WIDTH = 212;
    static final int HEIGHT = 520;
    private static final int GROUND = 0xFFE9EBEE;
    private static final int BLUE = 0xFF1A73E8;
    private static final int YELLOW = 0xFFFFD23F;
    private static final int RED = 0xFFC5221F;
    /** Where the dark panel begins, and the rider above it. */
    private static final float PANEL = 336;
    /** Middle of the signs at the left edge: the limit, and under it the rider's own speed. */
    private static final float SIGNS = 27;
    private static final float LIMIT = 228;
    private static final float OWN = 272;
    private static final float CLOSE_X = 184;
    private static final float CLOSE_Y = 308;

    final Bitmap bitmap = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888);
    /** There is a circle for the rider's speed. */
    boolean speed;
    /** The turn alone: the band writes the distance in the middle, very big. */
    boolean close;
    /** Drawn as going too fast. */
    boolean fast;
    /** Drawn with a position. */
    boolean known;
    /** Where the ground lies in it, or null without a map. */
    Frame frame;
    /** The speed limit drawn in it, or 0. */
    int limit;

    private BandPicture() {}

    /**
     * known: there is a position. Without a map of the place there is only a big arrow. close: the turn
     * alone. fast: over the speed limit, in red.
     */
    static BandPicture draw(Context c, String direction, String distance, String street, String trip, Bitmap icon,
            boolean known, int lat, int lon, double bearing, boolean close, boolean fast) {
        BandPicture b = new BandPicture();
        b.close = close;
        b.fast = fast;
        b.known = known;
        Canvas canvas = new Canvas(b.bitmap);
        if (close) {
            turn(canvas, direction, distance, street, trip, icon, fast);
            cross(canvas, WIDTH / 2f, 482);
            return b;
        }
        if (!known || !b.map(c, canvas, direction, distance, Turn.road(street), lat, lon, bearing, fast)) {
            canvas.drawColor(Color.BLACK);
            Drawing.arrow(canvas, direction, icon, new RectF(36, 130, 176, 270));
        }
        panel(canvas, direction, distance, street, trip, icon, fast);
        if (fast) {
            frame(canvas);
        }
        cross(canvas, CLOSE_X, CLOSE_Y);
        return b;
    }

    private boolean map(Context c, Canvas canvas, String direction, String distance, String road,
            int lat, int lon, double bearing, boolean fast) {
        double metres = Turn.metres(distance);
        Frame f;
        List<Roads.Road> near;
        Roads.Guide guide;
        try {
            Roads r = MapPicture.roads(c);
            guide = r.guide(lat, lon, bearing, metres, road, direction);
            f = new Frame(guide.lat, guide.lon, bearing, metres);
            near = r.around(lat, lon, (Frame.Y + 30) / f.scale);
            if (near.isEmpty()) {
                return false;
            }
        } catch (IOException | RuntimeException e) {
            Journal.add("no map for the Mi Band", e);
            return false;
        }
        Journal.add("Mi Band map: next " + road + " " + distance
                + (guide.path.isEmpty() ? ", way not found" : ", way found"));
        Matrix turn = new Matrix();
        turn.setRotate((float) -f.bearing);
        turn.postTranslate(Frame.X, Frame.Y);
        frame = f;
        double scale = f.scale;
        canvas.drawColor(GROUND);
        Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeCap(Paint.Cap.ROUND);
        line.setStrokeJoin(Paint.Join.ROUND);
        int[] fill = {0xFFFBD267, 0xFFFDE293, Color.WHITE, Color.WHITE};
        int[] edge = {0xFFE0A93A, 0xFFE3C26A, 0xFFBFC5CC, 0xFFCBD0D6};
        float[] widths = {15, 13, 11, 8};
        // All edges first, or a street would be cut off from the one it meets.
        for (int pass = 0; pass < 2; pass++) {
            for (int kind = 3; kind >= 0; kind--) {
                line.setColor(pass == 0 ? edge[kind] : fill[kind]);
                line.setStrokeWidth(widths[kind] + (pass == 0 ? 3 : 0));
                for (Roads.Road r : near) {
                    if (r.kind == kind) {
                        Path p = new Path();
                        for (int i = 0; i < r.lat.length; i++) {
                            MapPicture.add(p, r.lat[i], r.lon[i], guide.lat, guide.lon, scale);
                        }
                        p.transform(turn);
                        canvas.drawPath(p, line);
                    }
                }
            }
        }
        if (!guide.path.isEmpty()) {
            way(canvas, line, guide, turn, scale, !direction.equals("straight"));
        }
        int[] next = Roads.nextLimit(near, guide);
        limit = guide.current == null ? 0 : guide.current.speed;
        speed = limit > 0;
        if (speed) {
            Paint dark = new Paint(Paint.ANTI_ALIAS_FLAG);
            dark.setColor(0xFF3C4043);
            canvas.drawRoundRect(new RectF(SIGNS - 23, LIMIT - 23, SIGNS + 23, OWN + 23), 23, 23, dark);
            sign(canvas, SIGNS, LIMIT, 20, limit);
            dark.setColor(fast ? RED : BLUE);
            canvas.drawCircle(SIGNS, OWN, 20, dark);
        }
        if (next != null) {
            sign(canvas, SIGNS, 154, 17, next[0]);
            // The picture stays while the rider gets closer: no metres.
            label(canvas, SIGNS + 2, 183, "sắp tới", 12);
        }
        return true;
    }

    private static void way(Canvas canvas, Paint line, Roads.Guide guide, Matrix turn, double scale, boolean bend) {
        Path all = new Path(), before = new Path();
        for (int i = 0; i < guide.path.size(); i++) {
            int[] at = guide.path.get(i);
            MapPicture.add(all, at[0], at[1], guide.lat, guide.lon, scale);
            if (i <= guide.turn) {
                MapPicture.add(before, at[0], at[1], guide.lat, guide.lon, scale);
            }
        }
        all.transform(turn);
        before.transform(turn);
        line.setColor(0xFF0B57C9);
        line.setStrokeWidth(15);
        canvas.drawPath(all, line);
        line.setColor(BLUE);
        line.setStrokeWidth(11);
        canvas.drawPath(all, line);
        if (!bend) {
            return;
        }
        // A white arrow lying on the way around the turn.
        PathMeasure whole = new PathMeasure(all, false);
        float at = new PathMeasure(before, false).getLength();
        float from = Math.max(0, at - 30), to = Math.min(whole.getLength(), at + 26);
        if (to - at < 12) {
            return;
        }
        Path arrow = new Path();
        whole.getSegment(from, to - 6, arrow, true);
        line.setColor(Color.WHITE);
        line.setStrokeWidth(5);
        canvas.drawPath(arrow, line);
        float[] tip = new float[2], way = new float[2];
        whole.getPosTan(to, tip, way);
        Path head = new Path();
        head.moveTo(tip[0] + way[0] * 5, tip[1] + way[1] * 5);
        head.lineTo(tip[0] - way[0] * 11 - way[1] * 10, tip[1] - way[1] * 11 + way[0] * 10);
        head.lineTo(tip[0] - way[0] * 11 + way[1] * 10, tip[1] - way[1] * 11 - way[0] * 10);
        head.close();
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(0xFF0B57C9);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(3);
        p.setStrokeJoin(Paint.Join.ROUND);
        canvas.drawPath(head, p);
        p.setStyle(Paint.Style.FILL);
        p.setColor(Color.WHITE);
        canvas.drawPath(head, p);
    }

    /** Only for the preview; the band has it in band/Pictures.java. */
    private static void rider(Canvas canvas, float x, float y) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(0x661A73E8);
        canvas.drawCircle(x, y, 23, p);
        Path a = new Path();
        a.moveTo(x, y - 16);
        a.lineTo(x + 12, y + 12);
        a.lineTo(x, y + 6);
        a.lineTo(x - 12, y + 12);
        a.close();
        p.setColor(0xFF0B57C9);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(4);
        p.setStrokeJoin(Paint.Join.ROUND);
        canvas.drawPath(a, p);
        p.setStyle(Paint.Style.FILL);
        p.setColor(Color.WHITE);
        canvas.drawPath(a, p);
    }

    private static void sign(Canvas canvas, float x, float y, float r, int limit) {
        Paint p = Drawing.paint(0xFFE0302B, true);
        canvas.drawCircle(x, y, r, p);
        p.setColor(Color.WHITE);
        canvas.drawCircle(x, y, r * 0.76f, p);
        p.setColor(0xFF202124);
        p.setTextSize(limit > 99 ? r * 0.72f : r * 0.95f);
        canvas.drawText(String.valueOf(limit), x, y + p.getTextSize() * 0.36f, p);
    }

    private static void label(Canvas canvas, float x, float y, String text, float size) {
        Paint p = Drawing.paint(Color.WHITE, false);
        p.setTextSize(size);
        float half = p.measureText(text) / 2 + 6;
        Paint dark = new Paint(Paint.ANTI_ALIAS_FLAG);
        dark.setColor(0xFF3C4043);
        x = Math.max(x, half + 2);
        canvas.drawRoundRect(new RectF(x - half, y - size * 0.75f, x + half, y + size * 0.75f), size, size, dark);
        canvas.drawText(text, x, y + size * 0.36f, p);
    }

    private static void panel(Canvas canvas, String direction, String distance, String street, String trip,
            Bitmap icon, boolean fast) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(fast ? RED : 0xE62A2D31);
        canvas.drawRoundRect(new RectF(0, PANEL, WIDTH, HEIGHT + 40), 26, 26, p);
        if (far(distance)) {
            white(canvas, direction, icon, new RectF(10, PANEL + 17, 56, PANEL + 63));
        } else {
            Paint big = Drawing.paint(YELLOW, true);
            big.setTextSize(30);
            canvas.drawText(Turn.huaweiTitle(direction, ""), WIDTH / 2f, PANEL + 52, big);
        }
        // "7 phút · 2,4 km · Dự kiến 10:24"
        String[] parts = trip.split("\\s*·\\s*");
        boolean told = parts.length == 3;
        if (told) {
            label(canvas, WIDTH / 2f, 44, parts[2].replace("Dự kiến", "Đến"), 17);
        }
        Paint words = Drawing.paint(Color.WHITE, false);
        String say = say(direction, distance, street);
        List<String> lines;
        float size = 19;
        do {
            words.setTextSize(size--);
            lines = Drawing.wrap(say, words, 176);
        } while (size > 14 && (lines.size() > 2 || Drawing.widest(lines, words) > 176));
        float y = PANEL + (lines.size() > 1 ? 96 : 106);
        for (int i = 0; i < Math.min(2, lines.size()); i++) {
            canvas.drawText(lines.get(i) + (i == 1 && lines.size() > 2 ? "…" : ""), WIDTH / 2f, y + i * 21, words);
        }
        if (told) {
            words.setTextSize(15);
            words.setColor(fast ? Color.WHITE : 0xFFC4C9CF);
            canvas.drawText(parts[0] + " · " + parts[1], WIDTH / 2f, PANEL + 146, words);
        }
    }

    /** Only the turn: arrow above, the band's number in the middle (see index.ux), the street below. */
    private static void turn(Canvas canvas, String direction, String distance, String street, String trip,
            Bitmap icon, boolean fast) {
        canvas.drawColor(fast ? RED : 0xFF0B0D10);
        white(canvas, direction, icon, new RectF(38, 48, 174, 184));
        if (!far(distance)) {
            Paint big = Drawing.paint(YELLOW, true);
            big.setTextSize(36);
            canvas.drawText(Turn.huaweiTitle(direction, ""), WIDTH / 2f, 262, big);
        }
        Paint words = Drawing.paint(Color.WHITE, false);
        String say = say(direction, "1 m", street);
        List<String> lines;
        float size = 24;
        do {
            words.setTextSize(size--);
            lines = Drawing.wrap(say, words, 188);
        } while (size > 17 && (lines.size() > 3 || Drawing.widest(lines, words) > 188));
        for (int i = 0; i < Math.min(3, lines.size()); i++) {
            canvas.drawText(lines.get(i) + (i == 2 && lines.size() > 3 ? "…" : ""), WIDTH / 2f, 350 + i * 27, words);
        }
        String[] parts = trip.split("\\s*·\\s*");
        if (parts.length == 3) {
            words.setTextSize(16);
            words.setColor(fast ? Color.WHITE : 0xFFC4C9CF);
            canvas.drawText(parts[0] + " · " + parts[1], WIDTH / 2f, 446, words);
        }
    }

    /** "tại Ng. 1 P. Chùa Bộc về hướng P. Chùa Bộc": where is enough, both do not fit. */
    private static String say(String direction, String distance, String street) {
        return direction.equals("uturn") && street.startsWith("tại ")
                ? "Quay đầu " + street.split(" về hướng ")[0] : Turn.sentence(direction, distance, street);
    }

    /** Red all around, inside the round ends of the screen. */
    private static void frame(Canvas canvas) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(RED);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(18);
        canvas.drawRoundRect(new RectF(0, 0, WIDTH, HEIGHT), WIDTH / 2f, WIDTH / 2f, p);
    }

    /** Maps' own arrow, or ours, in white. */
    private static void white(Canvas canvas, String direction, Bitmap icon, RectF box) {
        Paint p = new Paint();
        p.setColorFilter(new android.graphics.PorterDuffColorFilter(Color.WHITE, android.graphics.PorterDuff.Mode.SRC_IN));
        int layer = canvas.saveLayer(box, p);
        Drawing.arrow(canvas, direction, icon, box);
        canvas.restoreToCount(layer);
    }

    private static void cross(Canvas canvas, float x, float y) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(0xFF17181A);
        canvas.drawCircle(x, y, 15, p);
        p.setColor(Color.WHITE);
        p.setStrokeWidth(3.5f);
        p.setStrokeCap(Paint.Cap.ROUND);
        canvas.drawLine(x - 5, y - 5, x + 5, y + 5, p);
        canvas.drawLine(x - 5, y + 5, x + 5, y - 5, p);
    }

    private static boolean far(String distance) {
        return Turn.metres(distance) > 0;
    }

    /** Written by the band over the picture, as it changes without a new one. Short, for big letters. */
    static String number(String distance) {
        return far(distance) ? distance.replaceAll("(\\d\\d),\\d+ km", "$1 km").replaceAll("(,\\d+) km", "$1km") : "";
    }

    /** For the preview in the app, which has no band to write the words. */
    static Bitmap withNumbers(BandPicture b, String distance, int speed) {
        Canvas canvas = new Canvas(b.bitmap);
        if (b.frame != null) {
            rider(canvas, Frame.X, Frame.Y);
        }
        Paint p = Drawing.paint(YELLOW, true);
        p.setTextSize(b.close ? 64 : 44);
        canvas.drawText(number(distance), b.close ? WIDTH / 2f : 133, b.close ? 270 : 392, p);
        if (speed >= 0) {
            p.setTextSize(19);
            p.setColor(Color.WHITE);
            canvas.drawText(String.valueOf(speed), SIGNS, OWN + 7, p);
        }
        return b.bitmap;
    }
}
