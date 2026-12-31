package app.maimonav;

import java.util.ArrayList;
import java.util.List;

/**
 * Enforcement cameras the police published, by junction: which of them the rider is coming up to. No
 * Android classes, so it can be tested on a PC.
 */
final class Cameras {
    private final List<int[]> places = new ArrayList<>();

    /** Lines of "lat lon" in 1e-6 degrees; # begins a remark. */
    Cameras(String text) {
        for (String line : text.split("\n")) {
            if (!line.isEmpty() && !line.startsWith("#")) {
                String[] n = line.trim().split(" ");
                places.add(new int[] {Integer.parseInt(n[0]), Integer.parseInt(n[1])});
            }
        }
    }

    int size() {
        return places.size();
    }

    /**
     * Whether one lies ahead within 150 m, on the line the rider moves on and not in the next street. A
     * bit wider once shown (was), or it would come and go. Without a direction there is no "ahead".
     */
    boolean ahead(int lat, int lon, double bearing, boolean was) {
        if (Double.isNaN(bearing)) {
            return false;
        }
        double sin = Math.sin(Math.toRadians(bearing)), cos = Math.cos(Math.toRadians(bearing));
        for (int[] p : places) {
            double east = Roads.x(p[1] - lon, lat), north = (p[0] - lat) * Roads.UNIT;
            double along = east * sin + north * cos, beside = Math.abs(east * cos - north * sin);
            if (along > (was ? -20 : 0) && along <= (was ? 170 : 150) && beside <= (was ? 60 : 40)) {
                return true;
            }
        }
        return false;
    }
}
