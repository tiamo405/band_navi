package app.maimonav;

import android.app.Notification;
import android.app.NotificationManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.Icon;
import android.os.Bundle;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import android.util.Log;

import java.util.Calendar;

/** Turns Google Maps' navigation notification into short cards for the watch. Ignores all others. */
public class MapsListener extends NotificationListenerService {
    private static final String TAG = "MaimoNav";
    private static final String MAPS = "com.google.android.apps.maps";
    private static final int SIZE = 48;

    /** Android really hands us the notifications; the permission alone does not say so. */
    static boolean connected;

    private String lastTurn = "";
    private String lastText = "";
    private int lastStage;

    @Override
    public void onCreate() {
        super.onCreate();
        Journal.open(this);
    }

    /** Picks up a route that was already running, e.g. after the phone restarted this service. */
    @Override
    public void onListenerConnected() {
        connected = true;
        Journal.add("notifications connected");
        for (StatusBarNotification sbn : getActiveNotifications()) {
            onNotificationPosted(sbn);
        }
    }

    @Override
    public void onListenerDisconnected() {
        connected = false;
        Journal.add("notifications disconnected");
    }

    /**
     * Android connects this service once, after an update or a restart. ColorOS refuses that while the app
     * is not running, and nobody tries again. Off and on makes Android connect it anew.
     */
    static void reconnect(Context c) {
        ComponentName me = new ComponentName(c, MapsListener.class);
        if (connected || !c.getSystemService(NotificationManager.class).isNotificationListenerAccessGranted(me)) {
            return;
        }
        Journal.add("notifications not connected, trying again");
        for (int state : new int[] {PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED}) {
            c.getPackageManager().setComponentEnabledSetting(me, state, PackageManager.DONT_KILL_APP);
        }
    }

    @Override
    public void onNotificationPosted(StatusBarNotification sbn) {
        if (!isNavigation(sbn)) {
            return;
        }
        Notification n = sbn.getNotification();
        Bundle x = n.extras;
        String title = string(x, Notification.EXTRA_TITLE);
        String[] parts = Turn.parts(title, string(x, Notification.EXTRA_TEXT));
        String distance = parts[0], street = parts[1];
        String text = title + " | " + street;
        if (!text.equals(lastText)) {
            lastText = text;
            Journal.add("Maps: " + text);
        }
        String direction = Turn.fromText(title + " " + street);
        if (Turn.ARRIVED.equals(direction)) {
            if (!direction.equals(lastTurn)) {
                lastTurn = direction;
                Cards.fromMaps(this, direction, "", street.isEmpty() ? "Đã đến nơi" : street, "", null);
            }
            return;
        }
        if (street.isEmpty()) {
            return;
        }
        Bitmap icon = bitmap(n.getLargeIcon());
        Calendar now = Calendar.getInstance();
        String trip = Turn.trip(string(x, Notification.EXTRA_SUB_TEXT),
                x.getInt(Notification.EXTRA_PROGRESS_MAX) - x.getInt(Notification.EXTRA_PROGRESS),
                now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE));
        if (direction == null) {
            direction = fromIcon(icon);
            // Once told, it stays: the two distances are rounded and may drift apart again.
            if (lastTurn.equals(Turn.APPROACH + "|" + street) || Turn.lastLeg(direction, distance, trip)) {
                direction = Turn.APPROACH;
            }
        }
        if (direction.equals(Turn.APPROACH)) {
            icon = null;
        }
        String turn = direction + "|" + street;
        int stage = Turn.stage(Turn.metres(distance));
        // A new instruction, or a distance step closer. Not every metre: each card buzzes the watch.
        if (turn.equals(lastTurn) && stage <= lastStage) {
            Cards.distance(this, distance);
            return;
        }
        lastTurn = turn;
        lastStage = stage;
        Cards.fromMaps(this, direction, distance, street, trip, icon);
    }

    @Override
    public void onNotificationRemoved(StatusBarNotification sbn) {
        if (isNavigation(sbn)) {
            Journal.add("Maps: route ended");
            lastTurn = "";
            lastText = "";
            lastStage = 0;
            Cards.clear(this);
        }
    }

    /** Maps has other lasting notifications (location sharing, downloads); this group is the route. */
    private static boolean isNavigation(StatusBarNotification sbn) {
        String group = sbn.getNotification().getGroup();
        return MAPS.equals(sbn.getPackageName()) && sbn.isOngoing()
                && group != null && group.startsWith("navigation");
    }

    /** Maps' arrow in its own size, or null. */
    private Bitmap bitmap(Icon icon) {
        Drawable d = icon == null ? null : icon.loadDrawable(this);
        if (d == null) {
            return null;
        }
        int w = d.getIntrinsicWidth() > 0 ? d.getIntrinsicWidth() : SIZE;
        int h = d.getIntrinsicHeight() > 0 ? d.getIntrinsicHeight() : SIZE;
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        d.setBounds(0, 0, w, h);
        d.draw(new Canvas(b));
        return b;
    }

    private static String fromIcon(Bitmap icon) {
        if (icon == null) {
            return Turn.UNKNOWN;
        }
        Bitmap b = Bitmap.createScaledBitmap(icon, SIZE, SIZE, true);
        int[] px = new int[SIZE * SIZE];
        b.getPixels(px, 0, SIZE, 0, 0, SIZE, SIZE);
        String direction = Turn.fromIcon(px, SIZE, SIZE);
        logIcon(px, direction);
        return direction;
    }

    /** Draws the arrow (not the street) into logcat, to tune the recognition against real icons. */
    private static void logIcon(int[] px, String direction) {
        boolean[] ink = Turn.ink(px, SIZE, SIZE);
        StringBuilder s = new StringBuilder("icon -> '").append(direction).append("'\n");
        for (int y = 0; y < SIZE; y += 3) {
            for (int x = 0; x < SIZE; x += 2) {
                s.append(ink[y * SIZE + x] ? '#' : '.');
            }
            s.append('\n');
        }
        Log.i(TAG, s.toString());
    }

    private static String string(Bundle x, String key) {
        CharSequence s = x.getCharSequence(key);
        return s == null ? "" : s.toString().trim();
    }
}
