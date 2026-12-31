package app.maimonav;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;

/**
 * The Gear Fit screen with the instruction on top, or on the left when worn sideways, and a small
 * street map in the rest, turned the way the rider faces. Roads (c) OpenStreetMap contributors, from the app's own file.
 */
final class MapPicture {
    /** Setting: draw the map too. Only counts together with Drawing.DRAW. */
    static final String MAP = "gear_map";
    /** Where the map is on the screen, upright and sideways; the band's back button is beyond. */
    private static final RectF TALL = new RectF(0, 116, Drawing.WIDTH, 348);
    private static final RectF WIDE = new RectF(170, 0, Drawing.RIGHT, Drawing.WIDTH);

    private static Roads roads;

    private MapPicture() {}

    static boolean chosen(Context c) {
        SharedPreferences p = c.getSharedPreferences("band_navi", Context.MODE_PRIVATE);
        return Drawing.chosen(c) && p.getBoolean(MAP, false);
    }

    static synchronized Roads roads(Context c) throws IOException {
        if (roads == null) {
            roads = new Roads(asset(c, "roads.bin"));
        }
        return roads;
    }

    private static byte[] asset(Context c, String name) throws IOException {
        try (InputStream in = c.getAssets().open(name)) {
            ByteArrayOutputStream out = new ByteArrayOutputStream(1 << 16);
            byte[] part = new byte[1 << 16];
            for (int n; (n = in.read(part)) > 0; ) {
                out.write(part, 0, n);
            }
            return out.toByteArray();
        }
    }

    private static Cameras cameras;

    /** Keep off the main thread. */
    static synchronized boolean camera(Context c, int lat, int lon, double bearing, boolean was) {
        try {
            if (cameras == null) {
                cameras = new Cameras(new String(asset(c, "cameras.txt"), StandardCharsets.UTF_8));
            }
            return cameras.ahead(lat, lon, bearing, was);
        } catch (IOException e) {
            Journal.add("no cameras", e);
            return false;
        }
    }

    /** The rider on the road, or null without a map. Keep off the main thread. */
    static Roads.Guide here(Context c, int lat, int lon, double bearing) {
        try {
            return roads(c).guide(lat, lon, bearing, 0, "", "");
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }

    /** The strip map for the Band 9, or null when the way is not known. Keep off the main thread. */
    static String[] strip(Context c, String direction, String distance, String street, int lat, int lon,
            double bearing) {
        try {
            String road = Turn.road(street);
            String[] cells = StripMap.cells(roads(c), lat, lon, bearing, Turn.metres(distance), road, direction);
            Journal.add("strip map: next " + road + " " + distance + (cells == null ? ", way not found" : ", way found"));
            return cells;
        } catch (IOException | RuntimeException e) {
            Journal.add("no strip map", e);
            return null;
        }
    }

    /**
     * Null when there is no map of this place. lat and lon in 1e-6 degrees; bearing in degrees, NaN
     * when not known, which puts north on top. Slow enough to keep off the main thread.
     */
    static Bitmap draw(Context c, boolean tall, String direction, String distance, String street, Bitmap icon,
            int lat, int lon, double bearing) {
        String road = Turn.road(street);
        RectF map = tall ? TALL : WIDE;
        Bitmap b = Bitmap.createBitmap(tall ? Drawing.WIDTH : Drawing.HEIGHT,
                tall ? Drawing.HEIGHT : Drawing.WIDTH, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(b);
        canvas.drawColor(Color.BLACK);
        if (!streets(c, canvas, map, tall ? 44 : 26, tall ? 140 : 72, tall ? 0.3 : 0.24, direction, distance,
                road, lat, lon, bearing)) {
            return null;
        }
        if (tall) {
            words(canvas, direction, distance, road, icon, Drawing.WIDTH, 80, 2);
        } else {
            words(canvas, direction, distance, road, icon, (int) WIDE.left - 4, 78, 3);
        }
        Paint edge = new Paint();
        edge.setColor(0xFF333A42);
        canvas.drawRect(tall ? new RectF(0, map.top - 1, map.right, map.top)
                : new RectF(map.left - 1, 0, map.left, map.bottom), edge);
        return b;
    }

    /**
     * Streets, way and rider in that part of the picture; false when there is no map of this place.
     * under: rider above the lower edge; ahead: up to the turn; small streets only above that scale.
     */
    private static boolean streets(Context c, Canvas canvas, RectF map, int under, int ahead, double small,
            String direction, String distance, String road, int lat, int lon, double bearing) {
        double metres = Turn.metres(distance);
        // The turn sits near the top of the map; far turns come into view later.
        float x = map.centerX(), y = map.bottom - under;
        double scale = Math.max(0.22, Math.min(1.1, ahead / Math.max(metres, 60)));
        List<Roads.Road> near;
        Roads.Guide guide;
        try {
            Roads r = roads(c);
            near = r.around(lat, lon, Math.max(260, map.height()) / scale);
            if (near.isEmpty()) {
                return false;
            }
            guide = r.guide(lat, lon, bearing, metres, road, direction);
            lat = guide.lat;
            lon = guide.lon;
            Journal.add("map: on " + (guide.current == null ? "no road" : guide.current.name.isEmpty()
                    ? "a road without a name" : guide.current.name) + ", next " + road + " " + distance
                    + (guide.path.isEmpty() ? ", way not found" : ", way found"));
        } catch (IOException | RuntimeException e) {
            Journal.add("no map", e);
            return false;
        }
        canvas.save();
        canvas.clipRect(map);
        Matrix turn = new Matrix();
        turn.setRotate(Double.isNaN(bearing) ? 0 : (float) -bearing);
        turn.postTranslate(x, y);
        Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeCap(Paint.Cap.ROUND);
        line.setStrokeJoin(Paint.Join.ROUND);
        int[] colors = {0xFFB4BEC8, 0xFF98A3AF, 0xFF77828E, 0xFF515B66};
        float[] widths = {7, 6, 5, 3.5f};
        Set<String> wanted = Roads.names(road);
        for (int kind = 3; kind >= 0; kind--) {
            for (Roads.Road r : near) {
                if (r.kind != kind || kind == 3 && scale < small) {
                    continue;
                }
                boolean next = wanted.contains(Roads.plain(r.name));
                line.setColor(next ? 0xFFD9A441 : colors[kind]);
                line.setStrokeWidth(widths[kind]);
                Path p = new Path();
                for (int i = 0; i < r.lat.length; i++) {
                    add(p, r.lat[i], r.lon[i], lat, lon, scale);
                }
                p.transform(turn);
                canvas.drawPath(p, line);
            }
        }
        if (!guide.path.isEmpty()) {
            Path p = new Path();
            for (int[] point : guide.path) {
                add(p, point[0], point[1], lat, lon, scale);
            }
            p.transform(turn);
            line.setColor(Color.BLACK);
            line.setStrokeWidth(13);
            canvas.drawPath(p, line);
            line.setColor(0xFFFFD600);
            line.setStrokeWidth(8);
            canvas.drawPath(p, line);
        }
        rider(canvas, x, y);
        if (guide.current != null && guide.current.speed > 0) {
            speed(canvas, map, guide.current.speed);
        }
        canvas.restore();
        return true;
    }

    static void add(Path p, int lat, int lon, int lat0, int lon0, double scale) {
        float x = (float) (Roads.x(lon - lon0, lat0) * scale);
        float y = (float) (-(lat - lat0) * Roads.UNIT * scale);
        if (p.isEmpty()) {
            p.moveTo(x, y);
        } else {
            p.lineTo(x, y);
        }
    }

    private static void rider(Canvas canvas, float x, float y) {
        Path p = new Path();
        p.moveTo(x, y - 14);
        p.lineTo(x + 11, y + 12);
        p.lineTo(x, y + 6);
        p.lineTo(x - 11, y + 12);
        p.close();
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setStrokeJoin(Paint.Join.ROUND);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(6);
        paint.setColor(Color.WHITE);
        canvas.drawPath(p, paint);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xFF1E88FF);
        canvas.drawPath(p, paint);
    }

    private static void speed(Canvas canvas, RectF map, int limit) {
        float x = map.right - 21, y = map.bottom - 21;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(0xFFE53935);
        canvas.drawCircle(x, y, 19, p);
        p.setColor(Color.WHITE);
        canvas.drawCircle(x, y, 14, p);
        p.setColor(Color.BLACK);
        p.setTypeface(Typeface.DEFAULT_BOLD);
        p.setTextAlign(Paint.Align.CENTER);
        p.setTextSize(limit > 99 ? 14 : 18);
        canvas.drawText(String.valueOf(limit), x, y + (limit > 99 ? 5 : 6.5f), p);
    }

    /** Arrow and distance side by side, the street in up to that many lines below. */
    private static void words(Canvas canvas, String direction, String distance, String road, Bitmap icon,
            int width, float below, int most) {
        boolean far = distance.isEmpty() || Turn.metres(distance) == 0;
        Drawing.arrow(canvas, direction, icon,
                far ? new RectF(width / 2f - 26, 6, width / 2f + 26, 58) : new RectF(5, 8, 51, 54));
        if (!far) {
            Paint p = Drawing.paint(Color.WHITE, true);
            float big = width > Drawing.WIDTH ? 36 : 30;
            p.setTextSize(big);
            p.setTextSize(Math.min(big, big * (width - 60) / p.measureText(distance)));
            canvas.drawText(distance, 54 + (width - 56) / 2f, 42, p);
        }
        Paint p = Drawing.paint(0xFFFFD27A, false);
        List<String> lines;
        float size = 24;
        do {
            p.setTextSize(size--);
            lines = Drawing.wrap(road, p, width - 6);
        } while (size > 15 && (lines.size() > most || Drawing.widest(lines, p) > width - 6
                || lines.size() > 2 && size > 19));
        float y = lines.size() == 1 ? below + 10 : below;
        float step = lines.size() > 2 ? 21 : 26;
        for (int i = 0; i < lines.size() && i < most; i++) {
            canvas.drawText(lines.get(i), width / 2f, y + i * step, p);
        }
    }
}
