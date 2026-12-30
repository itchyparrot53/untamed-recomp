package com.untamed.recomp;

import java.util.Locale;

/**
 * The ready made sets of picture settings, from the fastest to the best looking, and what the speed test knows about them.
 * The most frames, colours, sound and controls are the player's own and stay as they are.
 */
enum Quality {
    LOW("Low", 1, 40, 0.92f, "The fastest and coolest. The console's own detail, with simpler trees and less grass in the distance."),
    MEDIUM("Medium", 1, 70, 1, "The console's own detail on a sharper screen. Distant trees are a little simpler, but it's hard to spot."),
    HIGH("High", 2, 100, 1.65f, "Twice the console's detail. Distant riders, fences and signs are much clearer."),
    BEST("Best", 4, 100, 2.7f, "Four times the console's detail. The best looking, for the fastest devices only.");

    /** Frames per second that still feel right, and those that feel smooth. */
    static final int GOOD = 30;
    static final int SMOOTH = 45;

    final String title;
    final String about;
    final int detail;
    /** How far away trees and grass are drawn, in percent. */
    final int scenery;
    /** The time for a frame as a multiple of Medium's, measured on an AYN Thor. It's about the same with Turnip R4. */
    private final float cost;

    Quality(String title, int detail, int scenery, float cost, String about) {
        this.title = title;
        this.detail = detail;
        this.scenery = scenery;
        this.cost = cost;
        this.about = about;
    }

    /** The one that the settings match, or null after the player changed one by hand. */
    static Quality current(Prefs prefs) {
        for (Quality one : values()) {
            if (prefs.detail() == one.detail && prefs.scenery() == one.scenery && prefs.isOn(Prefs.UPSCALE) && prefs.isOn(Prefs.FAST)
                    && !prefs.isOn(Prefs.SHARP) && !prefs.isOn(Prefs.SMOOTH_EDGES)) {
                return one;
            }
        }
        return null;
    }

    static String name(Prefs prefs) {
        Quality now = current(prefs);
        return now == null ? "Custom" : now.title;
    }

    void choose(Prefs prefs) {
        prefs.setDetail(detail);
        prefs.setScenery(scenery);
        prefs.setOn(Prefs.UPSCALE, true);
        prefs.setOn(Prefs.FAST, true);
        prefs.setOn(Prefs.SHARP, false);
        prefs.setOn(Prefs.SMOOTH_EDGES, false);
    }

    /** What a speed test measured with one of the presets, and what follows for the others. */
    static final class Speed {
        final Quality tested;
        final float average;
        final float slowest;

        Speed(Quality tested, float average, float slowest) {
            this.tested = tested;
            this.average = average;
            this.slowest = slowest;
        }

        /** Frames per second to expect. */
        float of(Quality other) {
            return average * tested.cost / other.cost;
        }

        /** The best looking one that still plays well. */
        Quality forLooks() {
            return best(GOOD);
        }

        /** The best looking one that is smooth, or the fastest. */
        Quality forSpeed() {
            return best(SMOOTH);
        }

        private Quality best(int frames) {
            Quality found = LOW;
            for (Quality one : values()) {
                if (of(one) >= frames) {
                    found = one;
                }
            }
            return found;
        }

        @Override
        public String toString() {
            return String.format(Locale.ROOT, "%s %.1f %.1f", tested.name(), average, slowest);
        }

        static Speed parse(String text) {
            String[] parts = text.split(" ");
            try {
                return new Speed(valueOf(parts[0]), Float.parseFloat(parts[1]), Float.parseFloat(parts[2]));
            } catch (IllegalArgumentException | ArrayIndexOutOfBoundsException e) {
                return null;
            }
        }
    }
}
