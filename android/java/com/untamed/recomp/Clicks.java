package com.untamed.recomp;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.SoundPool;

/** The menu's two quiet clicks. As sounds of the system's kind, they are silent when the device is. */
final class Clicks {
    private static SoundPool pool;
    private static int tick;
    private static int press;

    private Clicks() {
    }

    /** Loads them ahead of the first one. */
    static void prepare(Context context) {
        if (pool == null) {
            Context app = context.getApplicationContext();
            pool = new SoundPool.Builder().setMaxStreams(2).setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()).build();
            tick = pool.load(app, R.raw.tick, 1);
            press = pool.load(app, R.raw.press, 1);
        }
    }

    static void tick(Context context) {
        play(context, tick);
    }

    static void press(Context context) {
        play(context, press);
    }

    private static void play(Context context, int sound) {
        if (pool != null && new Prefs(context).isOn(Prefs.CLICKS)) {
            pool.play(sound, 1, 1, 0, 0, 1);
        }
    }
}
