package com.untamed.recomp;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import java.io.IOException;

/** Keeps the build of the game going, at full speed, while the player does something else. */
public final class BuildService extends Service {
    /** What a screen wants to know. Called on the main thread. */
    interface Watcher {
        void onBuildChanged();
    }

    private static final int NOTE = 1;
    private static final String CHANNEL = "build";
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private static GameBuild build;
    private static GameBuild.Progress progress;
    private static String problem;
    private static Watcher watcher;

    private PowerManager.WakeLock awake;
    private long shown;

    static void start(Context context) {
        problem = null;
        context.startForegroundService(new Intent(context, BuildService.class));
    }

    static void stop() {
        if (build != null) {
            build.stop();
        }
    }

    static boolean isRunning() {
        return build != null;
    }

    static GameBuild.Progress progress() {
        return progress;
    }

    /** Why the last build ended, or null. */
    static String problem() {
        return problem;
    }

    static void watch(Watcher who) {
        watcher = who;
    }

    private static void changed() {
        if (watcher != null) {
            watcher.onBuildChanged();
        }
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int id) {
        NotificationManager notes = getSystemService(NotificationManager.class);
        notes.createNotificationChannel(new NotificationChannel(CHANNEL, "Building the game", NotificationManager.IMPORTANCE_LOW));
        startForeground(NOTE, note(new GameBuild.Progress(0, "Starting", -1)));
        String disc = new Prefs(this).disc();
        if (build != null || disc == null) {
            if (build == null) {
                stopSelf();
            }
            return START_NOT_STICKY;
        }
        awake = getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "untamed:build");
        awake.acquire(3 * 60 * 60 * 1000L);
        progress = null;
        GameBuild mine = new GameBuild(this, now -> MAIN.post(() -> show(now)));
        build = mine;
        new Thread(() -> {
            String found = null;
            try {
                mine.run(disc);
            } catch (GameBuild.Problem e) {
                found = e.getMessage();
            } catch (IOException | RuntimeException e) {
                android.util.Log.e("untamed", "the build failed", e);
                found = "Something went wrong and the build stopped. Try again and it will carry on from where it left off. If it keeps happening, "
                        + "make a support pack under Game logs.";
            }
            String result = mine.isStopped() ? null : found;
            MAIN.post(() -> {
                problem = result;
                build = null;
                stopForeground(STOP_FOREGROUND_REMOVE);
                stopSelf();
                changed();
            });
        }, "build").start();
        changed();
        // If the system ends the app, the next look at the launcher offers to go on.
        return START_NOT_STICKY;
    }

    private void show(GameBuild.Progress now) {
        progress = now;
        changed();
        if (build != null && SystemClock.elapsedRealtime() - shown > 1000) {
            shown = SystemClock.elapsedRealtime();
            getSystemService(NotificationManager.class).notify(NOTE, note(now));
        }
    }

    private Notification note(GameBuild.Progress now) {
        PendingIntent open = PendingIntent.getActivity(this, 0, new Intent(this, SetupActivity.class).putExtra(SetupActivity.BUILD, true),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        return new Notification.Builder(this, CHANNEL).setSmallIcon(R.drawable.ic_monochrome).setContentTitle("Building the game")
                .setContentText(now.what).setProgress(100, now.percent, false).setContentIntent(open).setOngoing(true)
                .setOnlyAlertOnce(true).build();
    }

    @Override
    public void onDestroy() {
        if (awake != null && awake.isHeld()) {
            awake.release();
        }
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
