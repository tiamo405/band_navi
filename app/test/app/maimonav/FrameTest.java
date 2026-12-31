package app.maimonav;

import java.util.Arrays;

/** Where the arrow stands on a picture for the Smart Band 10, and when it needs a new one. */
public final class FrameTest {
    private static final int LAT = 21000000;
    private static final int LON = 105800000;
    private static boolean failed;

    private static void check(String name, Object want, Object got) {
        boolean ok = want.equals(got);
        System.out.println((ok ? "ok   " : "FAIL ") + name + (ok ? "" : ": " + got + ", not " + want));
        failed |= !ok;
    }

    private static String at(Frame f, int north, int east) {
        // metres to 1e-6 degrees
        return Arrays.toString(f.at(LAT + (int) Math.round(north / Roads.UNIT),
                LON + (int) Math.round(east / Roads.x(1, LAT))));
    }

    public static void main(String[] args) {
        Frame north = new Frame(LAT, LON, 0, 310);
        check("start", "[106, 292]", at(north, 0, 0));
        check("half a pixel a metre, up", "[106, 192]", at(north, 200, 0));
        check("east is right", "[156, 292]", at(north, 0, 100));
        Frame east = new Frame(LAT, LON, 90, 310);
        check("riding east goes up", "[106, 192]", at(east, 0, 200));
        check("north is then left", "[56, 292]", at(east, 100, 0));
        check("arrow up", 0, east.arrow(92));
        check("arrow right", 4, east.arrow(180));
        check("arrow left, past north", 12, east.arrow(0));
        check("standing", 0, east.arrow(Double.NaN));
        int m100 = (int) Math.round(100 / Roads.UNIT);
        check("on the way", false, north.done(LAT + m100, LON, 10, 210));
        check("at the top", true, north.done(LAT + 4 * m100, LON, 0, 210));
        check("off to the side", true, north.done(LAT, LON + 2 * m100, 0, 210));
        check("other heading", true, north.done(LAT + m100, LON, 300, 210));
        check("heading just past north", false, north.done(LAT + m100, LON, 355, 210));
        check("far, then near", true, new Frame(LAT, LON, 0, 1000).done(LAT + m100, LON, 0, 230));
        check("soon the turn alone", false, north.done(LAT + m100, LON, 0, 110));
        check("distance not known", false, north.done(LAT + m100, LON, 0, -1));
        System.out.println(failed ? "FAILED" : "ALL PASSED");
        System.exit(failed ? 1 : 0);
    }
}
