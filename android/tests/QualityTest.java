package com.untamed.recomp;

/** What the speed test suggests, for slow, middling and fast devices. */
final class QualityTest {
    private static void expect(Quality tested, float average, Quality looks, Quality speed) {
        Quality.Speed result = new Quality.Speed(tested, average, average * 0.8f);
        if (result.forLooks() != looks || result.forSpeed() != speed) {
            throw new AssertionError(tested + " at " + average + ": " + result.forLooks() + " and " + result.forSpeed());
        }
        Quality.Speed again = Quality.Speed.parse(result.toString());
        if (again.tested != tested || Math.abs(again.average - average) > 0.06f) {
            throw new AssertionError("not read back: " + result);
        }
    }

    public static void main(String[] arguments) {
        // A device that is too slow for all of them, one like the AYN Thor, and one that has more than enough.
        expect(Quality.MEDIUM, 18, Quality.LOW, Quality.LOW);
        expect(Quality.MEDIUM, 42, Quality.MEDIUM, Quality.LOW);
        expect(Quality.HIGH, 25.6f, Quality.MEDIUM, Quality.LOW);
        expect(Quality.LOW, 200, Quality.BEST, Quality.BEST);
        expect(Quality.BEST, 60, Quality.BEST, Quality.BEST);
        if (Quality.Speed.parse("") != null || Quality.Speed.parse("NONE 1 2") != null || Quality.Speed.parse("LOW x 2") != null) {
            throw new AssertionError("read what is no result");
        }
        for (int i = 1; i < Quality.values().length; i++) {
            Quality.Speed one = new Quality.Speed(Quality.MEDIUM, 60, 50);
            if (one.of(Quality.values()[i]) > one.of(Quality.values()[i - 1])) {
                throw new AssertionError("a better one is faster");
            }
        }
        System.out.println("QualityTest passed");
    }
}
