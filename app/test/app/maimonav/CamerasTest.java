package app.maimonav;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;

/** Cameras count as ahead only on the rider's own line, not behind, beside or far away. */
public class CamerasTest {
    public static void main(String[] a) throws Exception {
        Cameras real = new Cameras(new String(Files.readAllBytes(Paths.get(a[0])), StandardCharsets.UTF_8));
        System.out.println(real.size() + " places");
        if (real.size() < 300) {
            throw new AssertionError("file");
        }
        // Riding north; 0.001 degrees are 111 m north, or 104 m east here.
        Cameras one = new Cameras("# remark\n21001000 105800000\n");
        check(true, one.ahead(21000000, 105800000, 0, false), "111 m ahead");
        check(false, one.ahead(21000000, 105800000, 180, false), "behind");
        check(false, one.ahead(21000000, 105801000, 0, false), "in the next street");
        check(false, one.ahead(20999000, 105800000, 0, false), "222 m is far");
        check(false, one.ahead(21000000, 105800000, Double.NaN, false), "no direction");
        check(false, one.ahead(21001100, 105800000, 0, false), "just passed");
        check(true, one.ahead(21001100, 105800000, 0, true), "just passed, still shown");
        check(false, one.ahead(21001300, 105800000, 0, true), "passed");
        System.out.println("ALL PASSED");
    }

    private static void check(boolean want, boolean got, String what) {
        if (want != got) {
            throw new AssertionError(what);
        }
    }
}
