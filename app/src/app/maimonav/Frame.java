package app.maimonav;

/**
 * Where the ground lies in one picture for the Smart Band 10. The picture stays on its screen while the
 * band moves an arrow over it, as every picture brings it closer to a restart. No Android classes, so it
 * can be tested on a PC.
 */
final class Frame {
    /** The rider when the picture is drawn. The turn then lies AHEAD pixels further up. */
    static final int X = 106;
    static final int Y = 292;
    private static final double AHEAD = 155;
    /** The arrow in band/src/common/r0.png to r15.png, each turned this much further. */
    private static final double STEP = 22.5;

    final int lat;
    final int lon;
    /** Degrees that point up. */
    final double bearing;
    /** Pixels in a metre. */
    final double scale;

    Frame(int lat, int lon, double bearing, double metres) {
        this.lat = lat;
        this.lon = lon;
        this.bearing = Double.isNaN(bearing) ? 0 : bearing;
        scale = scale(metres);
    }

    /** metres to the turn, not above 0 when not known. */
    private static double scale(double metres) {
        return metres <= 0 ? 0.5 : Math.max(0.3, Math.min(1.5, AHEAD / Math.max(metres, 60)));
    }

    /** The pixel for a place. */
    int[] at(int lat, int lon) {
        double east = Roads.x(lon - this.lon, this.lat) * scale, south = -(lat - this.lat) * Roads.UNIT * scale;
        double a = Math.toRadians(-bearing), cos = Math.cos(a), sin = Math.sin(a);
        return new int[] {(int) Math.round(X + east * cos - south * sin), (int) Math.round(Y + east * sin + south * cos)};
    }

    /** Which of the 16 arrows. */
    int arrow(double bearing) {
        return Double.isNaN(bearing) ? 0 : Math.floorMod((int) Math.round((bearing - this.bearing) / STEP), 16);
    }

    /** The rider needs a new picture: nearly out of this one, on another heading, or much closer to the turn. */
    boolean done(int lat, int lon, double bearing, double metres) {
        int[] p = at(lat, lon);
        return p[0] < 24 || p[0] > 188 || p[1] < 110 || p[1] > 322
                || !Double.isNaN(bearing) && Math.abs(Math.IEEEremainder(bearing - this.bearing, 360)) > 50
                // Closer than that the turn soon has the screen alone.
                || metres > 150 && scale(metres) > 2 * scale;
    }
}
