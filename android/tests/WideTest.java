package com.untamed.recomp;

/** What Wide gives for real screens. Run by scripts/test-wide.sh. */
public final class WideTest {
    public static void main(String[] args) {
        int bad = 0;
        // width, height, longer?, for the game, for the engine
        Object[][] screens = {{1920, 1080, false, 0, ""}, {1080, 1920, false, 0, ""}, {2688, 1216, true, 2211, "2688:1216"}, {1216, 2688, true, 2211, "2688:1216"},
            {2400, 1080, true, 2222, "2400:1080"}, {2340, 1080, true, 2167, "2340:1080"}, {3120, 1440, true, 2167, "3120:1440"}, {3840, 1644, true, 2336, "3840:1644"},
            {5120, 2160, true, 2370, "2560:1080"}, {1280, 960, false, 0, ""}, {2560, 1600, false, 0, ""}, {2208, 1768, false, 0, ""}, {1366, 768, false, 0, ""},
            {1280, 720, false, 0, ""}, {2160, 1080, true, 2000, "2160:1080"}, {0, 0, false, 0, ""}};
        for (Object[] one : screens) {
            Wide wide = new Wide((int) one[0], (int) one[1]);
            boolean ok = wide.isLonger() == (boolean) one[2] && (!wide.isLonger() || wide.shape() == (int) one[3] && wide.ratio().equals(one[4]));
            System.out.println((ok ? "ok   " : "BAD  ") + one[0] + "x" + one[1] + " " + (wide.isLonger() ? wide.shape() + " " + wide.ratio() : "stays 16:9"));
            bad += ok ? 0 : 1;
        }
        System.exit(bad);
    }
}
