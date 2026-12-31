package app.maimonav;

/** Which instructions of a ride make the Smart Band 10 buzz. */
public final class BuzzerTest {
    private static boolean failed;

    private static void check(String name, boolean want, boolean got) {
        System.out.println((want == got ? "ok   " : "FAIL ") + name);
        failed |= want != got;
    }

    public static void main(String[] args) {
        Buzzer b = new Buzzer();
        check("far away", false, b.allow("left", "A", 800, 0));
        check("200 m", true, b.allow("left", "A", 200, 60000));
        check("50 m", true, b.allow("left", "A", 50, 75000));
        check("50 m again", false, b.allow("left", "A", 50, 82000));
        // A missed turn: within ten seconds Maps names one way after another.
        check("next turn far", false, b.allow("right", "B", 500, 83000));
        check("looking for a way", false, b.allow("straight", "C", -1, 84000));
        check("another at 150 m, too soon", false, b.allow("left", "C", 150, 82500));
        check("another already here", true, b.allow("left", "D", 50, 85000));
        check("the same street much later", true, b.allow("left", "D", 200, 185000));
        check("arrived", true, b.allow(Turn.ARRIVED, "E", -1, 200000));
        check("arrived again", false, b.allow(Turn.ARRIVED, "E", -1, 201000));
        System.out.println(failed ? "FAILED" : "ALL PASSED");
        System.exit(failed ? 1 : 0);
    }
}
