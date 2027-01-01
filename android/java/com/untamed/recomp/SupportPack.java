package com.untamed.recomp;

import android.app.ActivityManager;
import android.app.ApplicationExitInfo;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.hardware.display.DisplayManager;
import android.net.Uri;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Environment;
import android.os.ParcelFileDescriptor;
import android.os.PowerManager;
import android.provider.MediaStore;
import android.util.Log;
import android.view.Display;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.text.SimpleDateFormat;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Date;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * One zip with what is needed to find a mistake: the device, the settings, the logs, and why the game ended. It never holds
 * anything of the disc, the built game or the player's save.
 */
final class SupportPack {
    static final String FOLDER = "support";
    private static final int LOGS = 5;
    /** The start of a log tells about the device, its end what went wrong. */
    private static final int LOG_START = 256 << 10;
    private static final int LOG_END = 2 << 20;
    private static final int EXITS = 12;

    private final Context context;
    private final Prefs prefs;
    private ZipOutputStream zip;

    SupportPack(Context context) {
        this.context = context;
        prefs = new Prefs(context);
    }

    private interface Part {
        void write() throws IOException;
    }

    /** Makes the zip in the app's own folder, in place of the last one. Not on the main thread. */
    File make() throws IOException {
        File folder = new File(context.getCacheDir(), FOLDER);
        GameBuild.delete(folder);
        if (!folder.mkdirs()) {
            throw new IOException("no folder for the pack");
        }
        File file = new File(folder, "untamed-support-" + new SimpleDateFormat("yyyyMMdd-HHmmss", Locale.ROOT).format(new Date()) + ".zip");
        try (ZipOutputStream out = new ZipOutputStream(new FileOutputStream(file))) {
            zip = out;
            add("about.txt", () -> write(about()));
            add("settings.txt", () -> write(settings()));
            add("how-the-game-ended.txt", () -> write(exits()));
            addExitTraces();
            addLogs();
            add("android-log.txt", this::writeAndroidLog);
            addFile("game-build-report.txt", GameBuild.reportFile(context));
            addFile("cheats.txt", Cheats.report(context));
        }
        return file;
    }

    /** A part that cannot be written says why, and the others still come. */
    private void add(String name, Part part) throws IOException {
        zip.putNextEntry(new ZipEntry(name));
        try {
            part.write();
        } catch (IOException | RuntimeException e) {
            Log.w("untamed", "support pack: " + name, e);
            write("\nThis part couldn't be written: " + e + "\n");
        }
        zip.closeEntry();
    }

    private void write(String text) throws IOException {
        zip.write(text.getBytes(StandardCharsets.UTF_8));
    }

    private void addFile(String name, File file) throws IOException {
        if (file.isFile()) {
            add(name, () -> Files.copy(file.toPath(), zip));
        }
    }

    private String about() throws IOException {
        StringBuilder text = new StringBuilder();
        PackageManager packages = context.getPackageManager();
        try {
            PackageInfo app = packages.getPackageInfo(context.getPackageName(), 0);
            line(text, "App", app.versionName + " (" + app.getLongVersionCode() + "), installed " + time(app.lastUpdateTime));
        } catch (PackageManager.NameNotFoundException e) {
            line(text, "App", "?");
        }
        line(text, "Written", time(System.currentTimeMillis()));
        line(text, "Device", Build.MANUFACTURER + " " + Build.MODEL + " (" + Build.DEVICE + ")");
        line(text, "Chip", Build.SOC_MANUFACTURER + " " + Build.SOC_MODEL + ", " + Runtime.getRuntime().availableProcessors() + " cores");
        line(text, "Android", Build.VERSION.RELEASE + ", patches of " + Build.VERSION.SECURITY_PATCH + ", build " + Build.DISPLAY);
        ActivityManager.MemoryInfo memory = new ActivityManager.MemoryInfo();
        context.getSystemService(ActivityManager.class).getMemoryInfo(memory);
        line(text, "Memory", megabytes(memory.totalMem) + ", free " + megabytes(memory.availMem) + (memory.lowMemory ? ", LOW" : ""));
        line(text, "Free storage", megabytes(context.getFilesDir().getUsableSpace()));
        Display screen = context.getSystemService(DisplayManager.class).getDisplay(Display.DEFAULT_DISPLAY);
        if (screen != null) {
            Display.Mode mode = screen.getMode();
            line(text, "Screen", mode.getPhysicalWidth() + "x" + mode.getPhysicalHeight() + ", " + Math.round(mode.getRefreshRate()) + " Hz");
        }
        BatteryManager battery = context.getSystemService(BatteryManager.class);
        line(text, "Battery", battery.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) + "%, "
                + (battery.isCharging() ? "charging" : "not charging") + ", heat level "
                + context.getSystemService(PowerManager.class).getCurrentThermalStatus() + " of 6");
        line(text, "Game built", GameBuild.library(context) == null ? "no" : "yes");
        line(text, "Build kit", GameBuild.kitId(context));
        line(text, "Disc image", disc());
        String driver = prefs.driver();
        line(text, "Graphics driver", driver.isEmpty() ? "built-in" : driver);
        Played played = Prefs.played(context);
        line(text, "Played", played.isKnown() ? played.length() + ", the last run " + (played.isEnded() ? "ended normally" : "closed "
                + "unexpectedly") : "never");
        Quality.Speed speed = prefs.speed();
        line(text, "Last speed test", speed == null ? "none" : speed.toString());
        return text.toString();
    }

    /** Its size and whether it opens. The name often tells which release it is; the folder is the player's own business. */
    private String disc() {
        String disc = prefs.disc();
        if (disc == null) {
            return "none chosen";
        }
        try (ParcelFileDescriptor file = Prefs.open(context, disc)) {
            return prefs.discName() + ", " + file.getStatSize() + " bytes, opens";
        } catch (IOException | RuntimeException e) {
            return prefs.discName() + ", does not open: " + e.getClass().getSimpleName();
        }
    }

    private String settings() {
        StringBuilder text = new StringBuilder();
        line(text, "Quality", Quality.name(prefs));
        for (Map.Entry<String, ?> one : new TreeMap<>(prefs.all()).entrySet()) {
            line(text, one.getKey(), String.valueOf(one.getValue()));
        }
        // With what the player never touched, as the game gets it.
        text.append("\nWhat the game starts with\n");
        line(text, "UNTAMED_SHAPE", prefs.shape());
        for (String option : prefs.arguments()) {
            if (!option.startsWith("--title.game_root")) {
                text.append(option).append('\n');
            }
        }
        return text.toString();
    }

    private String exits() {
        StringBuilder text = new StringBuilder("Newest first. Reason 2 with status 9: the app or Android closed it, as Exit in the menu does. 10 "
                + "or 11: the player closed it. 5: the game crashed. 4: the app crashed. 6: it stopped responding. 3: not enough memory.\n\n");
        for (ApplicationExitInfo exit : context.getSystemService(ActivityManager.class).getHistoricalProcessExitReasons(null, 0, EXITS)) {
            text.append(time(exit.getTimestamp())).append(' ').append(exit.getProcessName()).append(": reason ").append(exit.getReason())
                    .append(", status ").append(exit.getStatus()).append(", used ").append(exit.getRss() >> 10).append(" MB");
            if (exit.getDescription() != null) {
                text.append(", ").append(exit.getDescription());
            }
            text.append('\n');
        }
        return text.toString();
    }

    /** What Android wrote down about crashes and about times without an answer. */
    private void addExitTraces() throws IOException {
        int number = 0;
        for (ApplicationExitInfo exit : context.getSystemService(ActivityManager.class).getHistoricalProcessExitReasons(null, 0, EXITS)) {
            InputStream trace;
            try {
                trace = exit.getTraceInputStream();
            } catch (IOException e) {
                continue;
            }
            if (trace != null) {
                boolean isText = exit.getReason() == ApplicationExitInfo.REASON_ANR;
                add("ends/" + ++number + "-reason-" + exit.getReason() + (isText ? ".txt" : ".tombstone.pb"), () -> {
                    try (InputStream in = trace) {
                        in.transferTo(zip);
                    }
                });
            }
        }
    }

    private void addLogs() throws IOException {
        File[] logs = new File(context.getExternalFilesDir(null), "untamed/logs").listFiles((folder, name) -> name.endsWith(".log"));
        if (logs == null) {
            return;
        }
        Arrays.sort(logs, Comparator.comparingLong(File::lastModified).reversed());
        for (int i = 0; i < Math.min(LOGS, logs.length); i++) {
            File log = logs[i];
            add("logs/" + log.getName(), () -> writeLog(log));
        }
    }

    private void writeLog(File log) throws IOException {
        try (RandomAccessFile in = new RandomAccessFile(log, "r")) {
            long length = in.length();
            if (length <= LOG_START + LOG_END) {
                byte[] all = new byte[(int) length];
                in.readFully(all);
                zip.write(all);
                return;
            }
            byte[] part = new byte[LOG_START];
            in.readFully(part);
            zip.write(part);
            write("\n\n--- " + (length - LOG_START - LOG_END) + " bytes left out ---\n\n");
            part = new byte[LOG_END];
            in.seek(length - LOG_END);
            in.readFully(part);
            zip.write(part);
        }
    }

    /** An app sees only its own lines. */
    private void writeAndroidLog() throws IOException {
        Process process = new ProcessBuilder("logcat", "-d", "-v", "threadtime", "-t", "4000").redirectErrorStream(true).start();
        try (InputStream in = process.getInputStream()) {
            in.transferTo(zip);
        } finally {
            process.destroy();
        }
    }

    private static void line(StringBuilder text, String name, String value) {
        text.append(name).append(": ").append(value).append('\n');
    }

    private static String megabytes(long bytes) {
        return (bytes >> 20) + " MB";
    }

    private static String time(long at) {
        return new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.ROOT).format(new Date(at));
    }

    /** Puts a copy where every file manager and browser finds it. */
    static void keepInDownloads(Context context, File pack) throws IOException {
        ContentValues values = new ContentValues();
        values.put(MediaStore.Downloads.DISPLAY_NAME, pack.getName());
        values.put(MediaStore.Downloads.MIME_TYPE, SharedFiles.TYPE);
        values.put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS);
        ContentResolver files = context.getContentResolver();
        Uri place = files.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values);
        if (place == null) {
            throw new IOException("Android gave no place for the file");
        }
        try (OutputStream out = files.openOutputStream(place)) {
            Files.copy(pack.toPath(), out);
        }
    }
}
