package com.untamed.recomp;

import java.util.Locale;

/**
 * The shape of a picture that fills a screen longer than the console's 16:9, where the game shows more at the sides
 * (port/src/wide_view.cpp). It needs two values that say the same: one for the game and one for the engine.
 */
final class Wide {
    /** The engine takes no larger number in a ratio. */
    private static final int LARGEST = 4095;

    private final int width;
    private final int height;

    /** For a screen of this size, whichever way round it is. */
    Wide(int one, int other) {
        width = Math.max(one, other);
        height = Math.min(one, other);
    }

    /** False for 16:9 and all that is less wide, and for what is hardly wider. There the picture stays the console's. */
    boolean isLonger() {
        return height > 0 && width * 9L * 100 > height * 16L * 101;
    }

    /** For the game: how many times as wide as high, in thousandths. */
    int shape() {
        return Math.round(width * 1000f / height);
    }

    /** For the engine: the same as W:H. */
    String ratio() {
        int part = (width + LARGEST - 1) / LARGEST;
        return String.format(Locale.ROOT, "%d:%d", width / part, height / part);
    }
}
