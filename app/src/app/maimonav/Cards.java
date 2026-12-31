package app.maimonav;

import android.content.Context;
import android.graphics.Bitmap;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Sends cards to the chosen watches and keeps only the newest one on the phone. */
final class Cards {
    /** Package suffixes; "card" is the one labelled "look at the map". */
    private static final String[] KINDS = {"left", "right", "straight", "uturn", "card"};

    /** Last card, so that a newly chosen watch gets it at once: direction, distance, street, trip. */
    private static String[] last;
    /** Google Maps' own arrow for it, or null. */
    private static Bitmap lastIcon;

    /** Reading and drawing the map takes too long for the main thread. */
    private static final ExecutorService MAPS = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    /** The band's battery is small: the map moves only on the way to a near turn, seldom before. */
    private static final int NEAR = 300;
    private static final int SAMPLE_MS = 45000;
    /** Marks the end of a sample among the waiting tasks. */
    private static final Object SAMPLE = new Object();
    private static final int NEAR_MS = 5000;
    private static final int FAR_MS = 30000;
    private static final Buzzer BUZZER = new Buzzer();
    /** Counts cards, so that a map drawn for an older one is dropped. */
    private static int count;
    private static boolean busy;
    /** The Band 9 gets strip maps on this route, so the position is needed. */
    static boolean strip;
    /** The Mi Band shows the turn alone. */
    private static boolean close;
    /** The rider is over the speed limit. */
    private static boolean fast;
    /** Positions in a row that say so; one alone may be wrong. */
    private static int fastFor;
    private static final int SURE = 3;
    /** An enforcement camera lies ahead, and the rider wants to know. */
    private static boolean camera;
    /** Maps' last distance, and what was ridden since, both in metres. */
    private static double told;
    private static double gone;
    private static int goneLat;
    private static int goneLon;
    private static long drawnAt;
    private static int drawnLat;
    private static int drawnLon;
    private static double drawnBearing;
    /** The picture the Mi Band has, the instruction in it, and when and where it was drawn. */
    private static BandPicture onBand;
    private static String[] bandCard;
    private static long bandAt;
    private static int bandLat;
    private static int bandLon;
    /** Positions in a row on a road with another limit than the picture says. */
    private static int limitFor;

    private Cards() {}

    /** A sample from the app's screen: goes away by itself unless a real card follows. */
    static void sample(Context c, String direction, String distance, String street, String trip) {
        Context ctx = c.getApplicationContext();
        Journal.add("sample " + direction);
        send(ctx, direction, distance, street, trip);
        MAIN.removeCallbacksAndMessages(SAMPLE);
        MAIN.postAtTime(() -> clear(ctx), SAMPLE, SystemClock.uptimeMillis() + SAMPLE_MS);
    }

    /** A real instruction; icon may be null. */
    static void fromMaps(Context ctx, String direction, String distance, String street, String trip,
            Bitmap icon) {
        MAIN.removeCallbacksAndMessages(SAMPLE);
        Journal.add("instruction: " + direction + " " + distance + " " + street + " (" + trip + ")");
        send(ctx, direction, distance, street, trip, icon);
    }

    /** distance, street and trip as Google Maps words them; trip may be empty. */
    static void send(Context ctx, String direction, String distance, String street, String trip) {
        send(ctx, direction, distance, street, trip, null);
    }

    static void send(Context ctx, String direction, String distance, String street, String trip,
            Bitmap icon) {
        lastIcon = icon;
        last = new String[] {direction, distance, street, trip};
        told(distance);
        count++;
        // The map looks for a turn, and here there is none.
        boolean atEnd = direction.equals(Turn.ARRIVED) || direction.equals(Turn.APPROACH);
        boolean map = MapPicture.chosen(ctx) && !atEnd;
        Set<Watch> receivers = Watch.receivers(ctx);
        strip = receivers.contains(Watch.HUAWEI_BAND_9) && Watch.huaweiMap(ctx) && !atEnd;
        boolean mi = MiBand.chosen(ctx);
        if (map || strip || mi && !atEnd) {
            MapService.start(ctx);
        } else {
            MapService.stop(ctx);
        }
        boolean drawn = Drawing.chosen(ctx);
        // The bands without arrow packages share one card. The Band 9 comes first: it may be drawn.
        boolean shared = false;
        for (Watch w : Watch.values()) {
            if (receivers.contains(w) && !(drawn && w == Watch.GEAR_FIT) && !(mi && w == Watch.MI_BAND_10)) {
                if (w.packages == null && shared) {
                    Journal.add("same card for " + w.label);
                    continue;
                }
                shared |= w.packages == null;
                if (w == Watch.HUAWEI_BAND_9 && strip && MapService.known()) {
                    postStrip(ctx);
                } else {
                    post(ctx, w, direction, distance, street, trip);
                }
            } else if (w.packages != null) {
                cancel(ctx, w);
            }
        }
        if (!shared) {
            Poster.cancel(ctx);
        }
        close = MiBand.plain(ctx) || Turn.close(direction, Turn.metres(distance), false);
        if (mi) {
            boolean loud = BUZZER.allow(direction, street, Turn.metres(distance), SystemClock.elapsedRealtime());
            Runnable text = () -> post(ctx, Watch.MI_BAND_10, direction, distance, street, trip);
            camera &= MiBand.cameras(ctx);
            MiBand.camera(camera);
            if (keeps()) {
                MiBand.announce(ctx, distance, loud, text);
            } else {
                drawBand(ctx, loud, text);
            }
        } else {
            MiBand.end();
        }
        if (drawn) {
            Runnable text = () -> post(ctx, Watch.GEAR_FIT, direction, distance, street, trip);
            if (map && MapService.known()) {
                drawMap(ctx, text);
            } else {
                // Without a position yet: the arrow now, the map as soon as there is one.
                Drawing.send(ctx, Drawing.picture(Drawing.tall(ctx), direction, distance, street, icon), text);
            }
        } else {
            Drawing.clear();
        }
    }

    /** One card with the map as it is now: redrawing on the way would buzz the band each time. */
    private static void postStrip(Context c) {
        Context ctx = c.getApplicationContext();
        int card = count;
        String[] now = last;
        int lat = MapService.lat, lon = MapService.lon;
        double bearing = MapService.bearing;
        MAPS.execute(() -> {
            String[] cells = MapPicture.strip(ctx, now[0], now[1], now[2], lat, lon, bearing);
            MAIN.post(() -> {
                if (card == count && last != null) {
                    post(ctx, Watch.HUAWEI_BAND_9, now[0], now[1], now[2], now[3], cells);
                }
            });
        });
    }

    /** instead is null for a redraw on the way, which must not buzz. */
    private static void drawMap(Context c, Runnable instead) {
        Context ctx = c.getApplicationContext();
        int card = count;
        String[] now = last;
        Bitmap icon = lastIcon;
        int lat = MapService.lat, lon = MapService.lon;
        double bearing = MapService.bearing;
        boolean tall = Drawing.tall(ctx);
        busy = true;
        mark();
        MAPS.execute(() -> {
            Bitmap map = MapPicture.draw(ctx, tall, now[0], now[1], now[2], icon, lat, lon, bearing);
            MAIN.post(() -> {
                busy = false;
                if (card != count || last == null) {
                    return;
                }
                Bitmap b = map != null ? map : Drawing.picture(tall, now[0], now[1], now[2], icon);
                if (instead != null) {
                    Drawing.send(ctx, b, instead);
                } else {
                    Drawing.refresh(b);
                }
            });
        });
    }

    /** Remembers for what position the map is drawn. */
    private static void mark() {
        drawnAt = SystemClock.elapsedRealtime();
        drawnLat = MapService.lat;
        drawnLon = MapService.lon;
        drawnBearing = MapService.bearing;
    }

    /** instead is null for a redraw on the way; loud: the band buzzes with this one. */
    private static void drawBand(Context c, boolean loud, Runnable instead) {
        Context ctx = c.getApplicationContext();
        int card = count;
        String[] now = last;
        Bitmap icon = lastIcon;
        boolean known = MapService.known() && !now[0].equals(Turn.ARRIVED) && !now[0].equals(Turn.APPROACH);
        int lat = MapService.lat, lon = MapService.lon;
        double bearing = MapService.bearing;
        boolean alone = close, red = fast;
        bandAt = SystemClock.elapsedRealtime();
        limitFor = 0;
        MAPS.execute(() -> {
            BandPicture p = BandPicture.draw(ctx, now[0], now[1], now[2], now[3], icon, known, lat, lon, bearing, alone, red);
            if (instead != null || red) {
                Journal.picture(p.bitmap);
            }
            Bitmap b = p.bitmap;
            int[] px = new int[b.getWidth() * b.getHeight()];
            b.getPixels(px, 0, b.getWidth(), 0, 0, b.getWidth(), b.getHeight());
            byte[] png = Png.of(px, b.getWidth(), b.getHeight());
            MAIN.post(() -> {
                if (card == count && last != null) {
                    onBand = p;
                    bandCard = now;
                    bandLat = lat;
                    bandLon = lon;
                    MiBand.show(ctx, left(), png, p, loud, instead);
                }
            });
        });
    }

    /** The rider has a new position. */
    static void moved(Context ctx) {
        if (last == null || busy || !MapPicture.chosen(ctx)) {
            return;
        }
        double left = Turn.metres(last[1]);
        boolean near = left > 0 && left <= NEAR;
        if (SystemClock.elapsedRealtime() - drawnAt < (near ? NEAR_MS : FAR_MS)) {
            return;
        }
        double metres = Math.hypot((MapService.lat - drawnLat) * Roads.UNIT,
                Roads.x(MapService.lon - drawnLon, MapService.lat));
        double turned = Double.isNaN(MapService.bearing) ? 0 : Double.isNaN(drawnBearing) ? 180
                : Math.abs(Math.IEEEremainder(MapService.bearing - drawnBearing, 360));
        if (metres > (near ? 25 : 150) || turned > (near ? 30 : 60)) {
            drawMap(ctx, null);
        }
    }

    /** The Mi Band already shows this instruction, and the rider is still well inside its picture. */
    private static boolean keeps() {
        return MiBand.keeps() && onBand != null && bandCard[0].equals(last[0]) && bandCard[2].equals(last[2])
                && Turn.metres(bandCard[1]) > 0 == Turn.metres(last[1]) > 0
                && onBand.close == close && onBand.fast == fast && (close || atEnd() || onBand.frame != null
                && !onBand.frame.done(MapService.lat, MapService.lon, MapService.bearing, told));
    }

    private static boolean atEnd() {
        return last[0].equals(Turn.ARRIVED) || last[0].equals(Turn.APPROACH);
    }

    /** A new picture for the Mi Band, only when the rider leaves the old one: it takes some 150 until it restarts. */
    private static void follow(Context ctx, int lat, int lon, double bearing, int limit) {
        boolean need;
        if (MiBand.lost()) {
            need = true;
        } else if (onBand == null || close || atEnd()) {
            need = false;
        } else if (onBand.frame == null) {
            // Without a position, or off the map.
            need = !onBand.known || Math.hypot((lat - bandLat) * Roads.UNIT, Roads.x(lon - bandLon, lat)) > 200;
        } else {
            limitFor = limit == onBand.limit ? 0 : limitFor + 1;
            need = limitFor >= SURE || onBand.frame.done(lat, lon, bearing, told - gone);
        }
        if (need && MiBand.ready(SystemClock.elapsedRealtime() - bandAt)) {
            drawBand(ctx, false, null);
        }
    }

    /** For the Mi Band, at every position: the rider's speed and the limit of the road, and cameras ahead. */
    static void heed(Context c) {
        if (last == null || !MiBand.active()) {
            return;
        }
        Context ctx = c.getApplicationContext();
        int lat = MapService.lat, lon = MapService.lon, speed = MapService.speed;
        double bearing = MapService.bearing;
        // Standing still the position wanders a little.
        if (speed > 3 && goneLat != 0) {
            gone += Math.hypot((lat - goneLat) * Roads.UNIT, Roads.x(lon - goneLon, lat));
        }
        goneLat = lat;
        goneLon = lon;
        MAPS.execute(() -> {
            Roads.Guide on = MapPicture.here(ctx, lat, lon, bearing);
            int limit = on == null || on.current == null ? 0 : on.current.speed;
            boolean seen = MiBand.cameras(ctx) && MapPicture.camera(ctx, lat, lon, bearing, camera);
            MAIN.post(() -> {
                if (last == null) {
                    return;
                }
                if (seen != camera) {
                    camera = seen;
                    MiBand.camera(seen);
                    Journal.add(seen ? "camera ahead" : "no camera ahead");
                }
                MiBand.ride(left(), on == null ? lat : on.lat, on == null ? lon : on.lon, bearing);
                boolean now = Turn.tooFast(speed, limit, fast);
                if (now == fast || now && ++fastFor < SURE) {
                    fastFor = now ? fastFor : 0;
                    follow(ctx, lat, lon, bearing, limit);
                    return;
                }
                fastFor = 0;
                fast = now;
                Journal.add(now ? "too fast: " + speed + " where " + limit + " is allowed" : "speed is fine again");
                if (now && MiBand.buzzes(ctx)) {
                    MiBand.alarm();
                }
                drawBand(ctx, false, null);
            });
        });
    }

    /** Maps' distance, counted on as far as it can be. */
    private static String left() {
        String left = Turn.left(told, gone);
        return left == null ? last[1] : left;
    }

    private static void told(String distance) {
        told = Turn.metres(distance);
        gone = 0;
        goneLat = 0;
    }

    /** Every distance Maps counts down, for the next redraw of the map. */
    static void distance(Context ctx, String distance) {
        if (last != null && !distance.isEmpty()) {
            // The picture has words where the number goes now.
            boolean first = Turn.metres(last[1]) <= 0;
            last = new String[] {last[0], distance, last[2], last[3]};
            told(distance);
            if (MiBand.chosen(ctx)) {
                boolean now = MiBand.plain(ctx) || Turn.close(last[0], Turn.metres(distance), close);
                if (now != close || first) {
                    close = now;
                    drawBand(ctx, false, null);
                }
            }
            MiBand.distance(distance);
        }
    }

    private static void post(Context ctx, Watch watch, String direction, String distance, String street,
            String trip) {
        post(ctx, watch, direction, distance, street, trip, null);
    }

    /** cells: a strip map for the Band 9, or null. */
    private static void post(Context ctx, Watch watch, String direction, String distance, String street,
            String trip, String[] cells) {
        Journal.add("text card for " + watch.label + ": " + direction + " " + distance + " " + street);
        boolean pin = direction.equals(Turn.UNKNOWN) || direction.equals(Turn.ARRIVED)
                || direction.equals(Turn.APPROACH);
        String kind = pin ? "card" : direction;
        String title;
        String body;
        switch (watch) {
            case GEAR_FIT:
                title = Drawing.tall(ctx) ? Turn.gearTallTitle(direction, distance, street)
                        : Turn.gearTitle(direction, distance, street);
                body = street;
                break;
            case HUAWEI_BAND_9:
                title = Turn.huaweiTitle(direction, distance);
                if (Watch.huaweiDrawn(ctx) && Turn.huaweiCells(direction) != null) {
                    body = cells != null ? Turn.huaweiPicture(street, cells)
                            : Turn.huaweiDrawn(direction, distance, street);
                    // Under the arrow there is no room for the rest of the trip.
                    trip = "";
                } else {
                    body = Turn.huaweiBody(direction, distance, street);
                }
                break;
            case HUAWEI_BAND_7:
            case MI_BAND_10:
                title = Turn.huaweiTitle(direction, distance);
                body = Turn.huaweiBody(direction, distance, street);
                break;
            default:
                title = Turn.title(direction, distance, street);
                body = Turn.sentence(direction, distance, street);
        }
        // Without a distance the other two have the street in the title, the bands do not.
        String text = watch.packages == null ? Turn.withTrip(body, trip) : Turn.text(distance, body, trip);
        if (watch.packages == null) {
            // Mi Fitness sorts out cards with a progress bar, so with a Mi Band there is none.
            Poster.post(ctx, title, text, !Watch.receivers(ctx).contains(Watch.MI_BAND_10));
            return;
        }
        for (String k : KINDS) {
            if (!k.equals(kind)) {
                Poster.cancelVia(ctx, watch.packages, k);
            }
        }
        Poster.postVia(ctx, watch.packages, kind, title, text);
    }

    private static void cancel(Context ctx, Watch watch) {
        if (watch.packages == null) {
            Poster.cancel(ctx);
            return;
        }
        for (String k : KINDS) {
            Poster.cancelVia(ctx, watch.packages, k);
        }
    }

    static void switchTo(Context ctx, Watch watch) {
        watch.choose(ctx);
        if (Watch.mode(ctx) == Watch.ONE) {
            resend(ctx);
        }
    }

    /** After a change of settings. */
    static void resend(Context ctx) {
        if (last != null) {
            send(ctx, last[0], last[1], last[2], last[3], lastIcon);
        }
    }

    /** Gear Fit Manager lists only apps with an icon: show them to tick them there, then hide. */
    static void showIcons(Context ctx, boolean show) {
        for (Watch w : Watch.values()) {
            if (w.packages == null) {
                continue;
            }
            for (String k : KINDS) {
                Poster.showIcon(ctx, w.packages, k, show);
            }
        }
    }

    static void clear(Context ctx) {
        last = null;
        onBand = null;
        strip = false;
        close = false;
        fast = false;
        fastFor = 0;
        camera = false;
        count++;
        MapService.stop(ctx);
        Drawing.clear();
        MiBand.end();
        cancelAll(ctx);
    }

    private static void cancelAll(Context ctx) {
        for (Watch w : Watch.values()) {
            cancel(ctx, w);
        }
    }
}