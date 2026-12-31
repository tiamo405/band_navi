package app.maimonav;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Base64;

import com.xiaomi.xms.wearable.Wearable;
import com.xiaomi.xms.wearable.auth.Permission;
import com.xiaomi.xms.wearable.message.OnMessageReceivedListener;

import org.json.JSONException;
import org.json.JSONObject;

import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Shows the map in our own app on the Smart Band 10 (folder band), by way of Mi Fitness. One message
 * at a time, the next after Mi Fitness took the last. All of this runs on the main thread.
 */
final class MiBand {
    /** Setting: the map in the app on the band, not a text card. */
    static final String MAP = "mi_map";
    /** Setting: the band buzzes when the rider goes too fast; it turns red either way. */
    static final String BUZZ = "mi_speed_buzz";
    /**
     * Setting: the band's number in Mi Fitness ("did" in its log). Mi Fitness 3.60.0i always answers
     * that no band is connected, but takes messages for a band called by its number.
     */
    static final String NODE = "mi_node";
    /** Setting, with MAP: our app on the band, but only the instruction and never a map. */
    static final String PLAIN = "mi_plain";
    /** Setting: enforcement cameras ahead. Off means nothing of them at all. */
    static final String CAMERAS = "mi_cameras";
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    /** Characters of a picture in one message. */
    private static final int PART = 3000;
    /** Between two pictures; once the band was lost on this ride, no more haste. */
    private static final int PACE_MS = 2000;
    private static final int CAREFUL_MS = 5000;
    private static boolean careful;
    private static final int LOST_MS = 10000;
    /** From the order to open our app on the band until its page takes messages. */
    private static final int OPENING_MS = 1500;
    /** A page that opened late missed the first picture, and cannot say so. */
    private static final int AGAIN_MS = 6000;
    /** The numbers change at most this often. */
    private static final int WORDS_MS = 500;
    private static final Object LOST = new Object();
    private static final Object WORDS = new Object();

    private static final Deque<JSONObject> waiting = new ArrayDeque<>();
    /** The band as Mi Fitness calls it, once it let us in. */
    private static String node;
    private static boolean joining;
    private static boolean busy;
    /** A picture of this ride was sent, so our app should be on the band's screen. */
    private static boolean shown;
    private static long sentAt;
    private static long startedAt;
    private static long launchedAt;
    private static boolean active;
    private static int number;
    private static String distance = "";
    /** What the last picture has room for. */
    private static BandPicture look;
    /** The rider, on the road. */
    private static int lat;
    private static int lon;
    private static double bearing = Double.NaN;
    /** A camera ahead. */
    private static boolean eye;
    /** What the next words announce: 1 a new instruction, 2 going too fast, 0 nothing. */
    private static int buzz;
    private static long wordsAt;
    /** The words the band has. */
    private static String told = "";
    private static byte[] picture;
    /** The text card, until the band has the words. */
    private static Runnable instead;

    private MiBand() {}

    static boolean chosen(Context c) {
        return Watch.receivers(c).contains(Watch.MI_BAND_10)
                && c.getSharedPreferences("band_navi", Context.MODE_PRIVATE).getBoolean(MAP, false);
    }

    static boolean active() {
        return active;
    }

    static boolean plain(Context c) {
        return c.getSharedPreferences("band_navi", Context.MODE_PRIVATE).getBoolean(PLAIN, false);
    }

    /** A picture is on its way. */
    static boolean sending() {
        return busy || !waiting.isEmpty();
    }

    /** On the way and out of reach, e.g. while the band restarts. */
    static boolean lost() {
        return active && node == null;
    }

    /** since: milliseconds since the last map was drawn. */
    static boolean ready(long since) {
        return since >= (careful ? CAREFUL_MS : PACE_MS) && !sending();
    }

    /** card is posted when the band cannot be reached; null for a new picture on the way. */
    static void show(Context c, String far, byte[] png, BandPicture next, boolean loud, Runnable card) {
        active = true;
        distance = far;
        picture = png;
        look = next;
        if (card != null) {
            instead = card;
        }
        if (loud) {
            buzz = 1;
        }
        if (node == null) {
            join(c.getApplicationContext());
            return;
        }
        if (!shown) {
            // Being opened already: it gets the newest picture then.
            if (SystemClock.elapsedRealtime() - launchedAt > 2 * OPENING_MS) {
                launch(c.getApplicationContext());
            }
            return;
        }
        sendAll();
        if (loud) {
            reopen(c);
        }
    }

    /** The picture on the band is still good for what Maps says now. */
    static boolean keeps() {
        return shown && node != null;
    }

    /** Maps tells the same instruction again, closer: a buzz, but no new picture. */
    static void announce(Context c, String far, boolean loud, Runnable card) {
        distance = far;
        if (!loud) {
            words();
            return;
        }
        instead = card;
        waiting.add(nav(1));
        next();
        reopen(c);
    }

    /** The rider may have closed it: the turn is worth opening it again, but only once. */
    private static void reopen(Context c) {
        if (Turn.stage(Turn.metres(distance)) < 3) {
            launch(c.getApplicationContext());
        }
    }

    /** Maps counts down: only the number changes, without a buzz. */
    static void distance(String far) {
        distance = far;
        words();
    }

    /** A new position, on the road. */
    static void ride(String far, int newLat, int newLon, double newBearing) {
        distance = far;
        lat = newLat;
        lon = newLon;
        bearing = newBearing;
        words();
    }

    static void camera(boolean ahead) {
        eye = ahead;
    }

    /** Everything that changes without a new picture, as it is now. */
    private static void words() {
        // While a picture is on its way: the words that belong to it follow.
        if (!active || !shown || node == null || !waiting.isEmpty()) {
            return;
        }
        long wait = WORDS_MS - (SystemClock.elapsedRealtime() - wordsAt);
        if (wait > 0) {
            MAIN.removeCallbacksAndMessages(WORDS);
            MAIN.postAtTime(MiBand::words, WORDS, SystemClock.uptimeMillis() + wait);
            return;
        }
        JSONObject m = nav(0);
        if (m.toString().equals(told)) {
            return;
        }
        waiting.add(m);
        next();
    }

    static boolean buzzes(Context c) {
        return c.getSharedPreferences("band_navi", Context.MODE_PRIVATE).getBoolean(BUZZ, true);
    }

    static boolean cameras(Context c) {
        return c.getSharedPreferences("band_navi", Context.MODE_PRIVATE).getBoolean(CAMERAS, true);
    }

    /** The words with the next picture buzz for going too fast, unless they already announce a turn. */
    static void alarm() {
        if (buzz == 0) {
            buzz = 2;
        }
    }

    private static JSONObject nav(int loud) {
        wordsAt = SystemClock.elapsedRealtime();
        int[] p = look.frame == null ? new int[] {-1, -1} : look.frame.at(lat, lon);
        return message("nav", "n", number, "b", loud, "g", look.close ? 1 : 0, "d", BandPicture.number(distance),
                "v", look.speed && MapService.known() ? String.valueOf(MapService.speed) : "",
                "x", p[0], "y", p[1], "a", look.frame == null ? 0 : look.frame.arrow(bearing), "c", eye ? 1 : 0);
    }

    static void end() {
        if (!active) {
            return;
        }
        active = false;
        careful = false;
        buzz = 0;
        picture = null;
        instead = null;
        waiting.clear();
        // Also when the band never said that it is open: otherwise the last map would stay there.
        if (node != null) {
            waiting.add(message("end"));
            next();
        }
        shown = false;
    }

    private static void join(Context c) {
        if (joining) {
            return;
        }
        joining = true;
        context = c;
        Wearable.getNodeApi(c).getConnectedNodes()
                .addOnSuccessListener(nodes -> MAIN.post(() -> {
                    String id = nodes == null || nodes.isEmpty()
                            ? c.getSharedPreferences("band_navi", Context.MODE_PRIVATE).getString(NODE, null)
                            : nodes.get(0).id;
                    if (id == null) {
                        failed("no band in Mi Fitness, and its number is not known", null);
                    } else {
                        ask(c, id);
                    }
                }))
                .addOnFailureListener(e -> MAIN.post(() -> failed("no answer from Mi Fitness", e)));
    }

    /** The first time Mi Fitness asks the user. */
    private static void ask(Context c, String id) {
        Wearable.getAuthApi(c).checkPermission(id, Permission.DEVICE_MANAGER)
                .addOnSuccessListener(yes -> MAIN.post(() -> {
                    if (yes) {
                        listen(c, id);
                        return;
                    }
                    Wearable.getAuthApi(c).requestPermission(id, Permission.DEVICE_MANAGER)
                            .addOnSuccessListener(got -> MAIN.post(() -> listen(c, id)))
                            .addOnFailureListener(e -> MAIN.post(() -> failed("not allowed", e)));
                }))
                .addOnFailureListener(e -> MAIN.post(() -> failed("permission not known", e)));
    }

    private static final OnMessageReceivedListener EARS = (id, bytes) ->
            MAIN.post(() -> heard(new String(bytes, StandardCharsets.UTF_8)));

    private static Context context;

    private static void listen(Context c, String id) {
        // A listener left from before makes adding one fail.
        Runnable add = () -> Wearable.getMessageApi(c).addListener(id, EARS)
                .addOnSuccessListener(v -> MAIN.post(() -> {
                    joining = false;
                    node = id;
                    Journal.add("Mi Band: joined");
                    if (active) {
                        launch(c);
                    }
                }))
                .addOnFailureListener(e -> MAIN.post(() -> failed("cannot listen", e)));
        Wearable.getMessageApi(c).removeListener(id)
                .addOnSuccessListener(v -> MAIN.post(add))
                .addOnFailureListener(e -> MAIN.post(add));
    }

    private static void launch(Context c) {
        launchedAt = SystemClock.elapsedRealtime();
        boolean first = !shown;
        Wearable.getNodeApi(c).launchWearApp(node, "/pages/index")
                .addOnSuccessListener(v -> MAIN.post(() -> {
                    Journal.add("Mi Band: app opened");
                    // What comes before its page is there is lost, and it does not always say when it is.
                    MAIN.postDelayed(() -> {
                        // On the way the next picture comes by itself.
                        if (active && node != null && !sending()
                                && (!shown || SystemClock.elapsedRealtime() - sentAt > OPENING_MS / 2)) {
                            sendAll();
                        }
                    }, OPENING_MS);
                    if (first) {
                        MAIN.postDelayed(() -> {
                            if (keeps() && active && !sending()) {
                                sendAll();
                            }
                        }, AGAIN_MS);
                    }
                }))
                .addOnFailureListener(e -> MAIN.post(() -> failed("app not opened", e)));
    }

    private static void heard(String text) {
        JSONObject m;
        try {
            m = new JSONObject(text);
        } catch (JSONException e) {
            Journal.add("Mi Band says " + text);
            return;
        }
        Journal.add("Mi Band says " + m);
        String type = m.optString("t");
        if (type.equals("hi") && active) {
            sendAll();
        }
    }

    private static void sendAll() {
        for (JSONObject m : waiting) {
            // Not sent yet, and must not get lost with the picture it came with.
            int loud = m.optInt("b");
            buzz = buzz == 0 ? loud : loud == 0 ? buzz : Math.min(buzz, loud);
        }
        waiting.clear();
        String text = Base64.encodeToString(picture, Base64.NO_WRAP);
        int parts = (text.length() + PART - 1) / PART;
        number++;
        for (int i = 0; i < parts; i++) {
            waiting.add(message("img", "n", number, "i", i, "c", parts,
                    "p", text.substring(i * PART, Math.min(text.length(), (i + 1) * PART))));
        }
        // After the picture: they lie where that has room for them.
        waiting.add(nav(buzz));
        buzz = 0;
        shown = true;
        startedAt = SystemClock.elapsedRealtime();
        next();
    }

    private static void next() {
        if (busy || node == null || waiting.isEmpty()) {
            return;
        }
        busy = true;
        JSONObject next = waiting.poll();
        // The numbers as they are by now, not as they were before the picture.
        JSONObject m = next.optString("t").equals("nav") ? nav(next.optInt("b")) : next;
        MAIN.postAtTime(() -> failed("no answer to a message", null), LOST,
                SystemClock.uptimeMillis() + LOST_MS);
        Wearable.getMessageApi(context).sendMessage(node, m.toString().getBytes(StandardCharsets.UTF_8))
                .addOnSuccessListener(v -> MAIN.post(() -> {
                    MAIN.removeCallbacksAndMessages(LOST);
                    busy = false;
                    if (m.optString("t").equals("nav")) {
                        instead = null;
                        told = m.toString();
                    } else if (m.optString("t").equals("img") && m.optInt("i") == m.optInt("c") - 1) {
                        sentAt = SystemClock.elapsedRealtime();
                        Journal.add("Mi Band: picture " + m.optInt("n") + ", " + m.optInt("c") + " part(s) in "
                                + (sentAt - startedAt) + " ms");
                    }
                    next();
                }))
                .addOnFailureListener(e -> MAIN.post(() -> failed("message not sent", e)));
    }

    /** The next card starts from the beginning. */
    private static void failed(String what, Exception e) {
        Journal.add("Mi Band: " + what + (e == null ? "" : ": " + e));
        MAIN.removeCallbacksAndMessages(LOST);
        waiting.clear();
        careful = true;
        joining = false;
        busy = false;
        shown = false;
        node = null;
        Runnable card = instead;
        instead = null;
        if (card != null && active) {
            card.run();
        }
    }

    private static JSONObject message(String type, Object... pairs) {
        JSONObject m = new JSONObject();
        put(m, "t", type);
        for (int i = 0; i < pairs.length; i += 2) {
            put(m, (String) pairs[i], pairs[i + 1]);
        }
        return m;
    }

    private static void put(JSONObject m, String key, Object value) {
        try {
            m.put(key, value);
        } catch (JSONException e) {
            throw new IllegalArgumentException(e);
        }
    }
}
