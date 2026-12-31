package app.maimonav;

/**
 * When the Smart Band 10 buzzes for a turn. Its screen follows the ride by itself, so it buzzes only when
 * the turn is near, and not again and again while Maps looks for a new way. No Android classes, so it can
 * be tested on a PC.
 */
final class Buzzer {
    private String turn = "";
    private int step;
    private long at = Long.MIN_VALUE / 2;

    /** now in milliseconds. True at 200 m, at 50 m and on arrival. */
    boolean allow(String direction, String street, double metres, long now) {
        int near = direction.equals(Turn.ARRIVED) ? 3 : direction.equals("straight") ? 0 : Turn.stage(metres);
        if (near < 2) {
            return false;
        }
        String what = direction + "|" + street;
        long since = now - at;
        boolean same = what.equals(turn);
        // Another turn that is already here is always told. Else what was held back comes at 50 m.
        if (same ? near <= step && since < 60000 || since < 5000 : near == 2 && since < 8000) {
            return false;
        }
        turn = what;
        step = near;
        at = now;
        return true;
    }
}
