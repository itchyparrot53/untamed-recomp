package com.untamed.recomp;

import android.app.ActivityManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** What the app remembers: the player's disc image, how far the setup is, and the settings. */
final class Prefs {
    static final String SMOOTH_EDGES = "smoothEdges";
    static final String FRAME_RATE = "frameRate";
    static final String SAVE_MEMORY = "saveMemory";
    static final String VIBRATION = "vibration";
    static final String VOLUME = "volume";
    static final int REPORT_SECONDS = 10;
    static final String SHARP = "sharp";
    static final String FAST = "fast";
    static final String UPSCALE = "upscale";
    static final String VIVID = "vivid";
    static final String WIDE = "widescreen";
    /** Of the launcher: the moving picture and the clicks. */
    static final String MOVING = "moving";
    static final String CLICKS = "clicks";
    /** The controls on the screen, and where the player put them. */
    static final String TOUCH = "touch";
    private static final String TOUCH_LAYOUT = "touchLayout";
    /** Whether to ask GitHub for a newer version now and then. */
    static final String UPDATES = "updates";
    private static final String NEWEST = "newestVersion";
    private static final String LOOKED_AT = "lookedAt";

    /** How much is drawn: the console's 1280x720, twice as many pixels, four times as many. */
    static final int[] DETAILS = {1, 2, 4};
    private static final String DETAIL = "detail";
    private static final String SCENERY = "scenery";
    private static final String SPEED = "speed";
    private static final String BACKUP = "lastBackup";

    /** The choices for the most frames per second. */
    static final int[] LIMITS = {30, 40, 60, 120};
    private static final String LIMIT = "limit";
    private static final String DRIVER = "driver";

    private static final String DISC = "disc";
    private static final String DISC_NAME = "discName";
    private static final String READY = "ready";

    private final Context context;
    private final SharedPreferences store;

    Prefs(Context context) {
        this.context = context;
        // The game's menu changes settings in the game's process. This mode, old but working, looks for that.
        store = context.getSharedPreferences("untamed", Context.MODE_MULTI_PROCESS);
    }

    /** The checked disc image as a content URI or a path, or null. */
    String disc() {
        return store.getString(DISC, null);
    }

    String discName() {
        return store.getString(DISC_NAME, "");
    }

    void setDisc(String disc, String name) {
        store.edit().putString(DISC, disc).putString(DISC_NAME, name).apply();
    }

    /** True once the player has been through the whole setup. */
    boolean isReady() {
        return disc() != null && store.getBoolean(READY, false);
    }

    void setReady(boolean ready) {
        store.edit().putBoolean(READY, ready).apply();
    }

    boolean isOn(String key) {
        return store.getBoolean(key, key.equals(VIBRATION) || key.equals(SAVE_MEMORY) || key.equals(FAST) || key.equals(UPSCALE) || key.equals(WIDE)
                || key.equals(UPDATES) || key.equals(MOVING) || key.equals(CLICKS));
    }

    void setOn(String key, boolean on) {
        store.edit().putBoolean(key, on).commit();
    }

    /** Percent, from 0 to 100. */
    int volume() {
        return store.getInt(VOLUME, 100);
    }

    void setVolume(int percent) {
        store.edit().putInt(VOLUME, percent).commit();
    }

    int detail() {
        return store.getInt(DETAIL, 1);
    }

    void setDetail(int times) {
        store.edit().putInt(DETAIL, times).commit();
    }

    /** How far away trees and grass are drawn, in percent of what the game wants. */
    int scenery() {
        return store.getInt(SCENERY, (detail() > 1 ? Quality.HIGH : Quality.MEDIUM).scenery);
    }

    void setScenery(int percent) {
        store.edit().putInt(SCENERY, percent).commit();
    }

    /** What the last speed test found, or null. */
    Quality.Speed speed() {
        return Quality.Speed.parse(store.getString(SPEED, ""));
    }

    void setSpeed(Quality.Speed speed) {
        store.edit().putString(SPEED, speed.toString()).commit();
    }

    /** Everything that is stored, for the support pack. Where the disc image lies is left out. */
    java.util.Map<String, ?> all() {
        java.util.Map<String, Object> all = new java.util.HashMap<>(store.getAll());
        all.remove(DISC);
        return all;
    }

    /** The shape of this device's whole screen. */
    Wide screen() {
        android.graphics.Rect all = context.getSystemService(android.view.WindowManager.class).getMaximumWindowMetrics().getBounds();
        return new Wide(all.width(), all.height());
    }

    /** What the setting for a wider view says. On a 16:9 screen it has nothing to do, and a player may wonder why. */
    String wideHint() {
        return screen().isLonger() ? "Fills this screen and shows more of the track at the sides. Nothing in a race is stretched."
                : "For screens longer than 16:9. This one isn't, so it changes nothing here.";
    }

    boolean isWide() {
        return isOn(WIDE) && screen().isLonger();
    }

    /** What the game program reads about it, 0 for its own 16:9. */
    String shape() {
        return String.valueOf(isWide() ? screen().shape() : 0);
    }

    /** The id of the graphics driver, empty for the phone's own. */
    String driver() {
        return store.getString(DRIVER, Drivers.SYSTEM);
    }

    void setDriver(String id) {
        store.edit().putString(DRIVER, id).commit();
    }

    /** The most frames per second to draw. */
    int limit() {
        return store.getInt(LIMIT, 60);
    }

    void setLimit(int frames) {
        store.edit().putInt(LIMIT, frames).commit();
    }

    /** The newest version that GitHub told of, and when. */
    String newestVersion() {
        return store.getString(NEWEST, "");
    }

    long lookedAt() {
        return store.getLong(LOOKED_AT, 0);
    }

    void setNewestVersion(String version) {
        store.edit().putString(NEWEST, version).putLong(LOOKED_AT, System.currentTimeMillis()).commit();
    }

    String touchLayout() {
        return store.getString(TOUCH_LAYOUT, "");
    }

    void setTouchLayout(String layout) {
        store.edit().putString(TOUCH_LAYOUT, layout).commit();
    }

    /** The settings of the engine that count at once, each as its name and value. */
    List<String[]> live() {
        List<String[]> list = new ArrayList<>();
        list.add(new String[] {"hid.vibration", String.valueOf(isOn(VIBRATION))});
        list.add(new String[] {"apu.gain", String.format(Locale.ROOT, "%.2f", volume() / 100f)});
        list.add(new String[] {"gpu.xenos.present_upscale", String.valueOf(isOn(UPSCALE) || isOn(VIVID))});
        list.add(new String[] {"gpu.xenos.present_vividness", isOn(VIVID) ? "0.6" : "0"});
        return list;
    }

    /** Those that the game's menu offers and that wait for the next start, in one text to compare. */
    String fixed() {
        return detail() + " " + isOn(SMOOTH_EDGES) + " " + isOn(WIDE) + " " + driver();
    }

    /** The settings as options of the game program. */
    List<String> arguments() {
        List<String> list = new ArrayList<>();
        list.add("--title.game_root=" + disc());
        list.add("--gpu.xenos.swap_post_effect=" + (isOn(SMOOTH_EDGES) ? "fxaa" : "none"));
        list.add("--gpu.vulkan.pipeline_limit=" + (isOn(SAVE_MEMORY) ? 600 : 0));
        for (String[] setting : live()) {
            list.add("--" + setting[0] + "=" + setting[1]);
        }
        // A controller that connects later is still player one.
        list.add("--hid.shared_pads=true");
        // What makes it fast on a phone. The engine has all of it off, as PC graphics cards need none of it.
        if (isOn(FAST)) {
            list.add("--gpu.vulkan.hoist_uploads=1");
            list.add("--gpu.vulkan.merge_passes=1");
            list.add("--gpu.vulkan.trim_passes=1");
            list.add("--gpu.vulkan.resolve_to_texture=true");
            list.add("--gpu.vulkan.specialize_textures=true");
            list.add("--gpu.vulkan.fast_pixel_math=true");
            list.add("--gpu.vulkan.clear_without_msaa=1");
            list.add("--gpu.vulkan.submission_thread=true");
            list.add("--gpu.xenos.skip_transfers=2");
            list.add("--gpu.xenos.msaa_off=" + (isOn(SHARP) ? 0 : 1));
            list.add("--gpu.vulkan.coverage_as_cut=" + !isOn(SHARP));
            // The console's memory in one piece, and no geometry shaders: the same picture, a little faster.
            list.add("--gpu.vulkan.memory_as_texels=true");
            list.add("--gpu.vulkan.force_convert_quad_lists_to_triangle_lists=true");
            list.add("--gpu.vulkan.force_expand_point_sprites_in_vs=true");
            list.add("--gpu.vulkan.force_expand_rectangle_lists_in_vs=true");
        }
        if (isWide()) {
            list.add("--gpu.xenos.present_aspect=" + screen().ratio());
        }
        // Sharpening on top made every picture score worse (scripts/score.py).
        list.add("--gpu.xenos.present_sharpness=0");
        // Twice the lines look better than twice the columns: 83 against 77 of 100 (scripts/score.py).
        list.add("--gpu.resolution_scale_x=" + (detail() >= 4 ? 2 : 1));
        list.add("--gpu.resolution_scale_y=" + (detail() >= 2 ? 2 : 1));
        File driver = Drivers.library(context, driver());
        if (driver != null) {
            list.add("--gpu.vulkan.driver_file=" + driver.getPath());
        }
        // Ten seconds between the lines of the game log that say what a frame costs.
        list.add("--gpu.vulkan.work_report_seconds=" + REPORT_SECONDS);
        // New things in the picture may come a moment late, but the picture does not stand still for them.
        list.add("--gpu.vulkan.async_hold_milliseconds=" + 30);
        list.add("--gpu.vulkan.log_stops_milliseconds=" + 150);
        return list;
    }

    /** True the first time only, for a question that is not to be asked again. */
    boolean mayAskOnce(String question) {
        boolean first = !store.getBoolean("asked " + question, false);
        store.edit().putBoolean("asked " + question, true).apply();
        return first;
    }

    /** True the first few times. */
    boolean mayTell(String what, int times) {
        int told = store.getInt("told " + what, 0);
        store.edit().putInt("told " + what, told + 1).commit();
        return told < times;
    }

    /** Opens a disc image to read it. */
    static ParcelFileDescriptor open(Context context, String disc) throws IOException {
        if (!disc.startsWith("content:")) {
            return ParcelFileDescriptor.open(new File(disc), ParcelFileDescriptor.MODE_READ_ONLY);
        }
        try {
            ParcelFileDescriptor file = context.getContentResolver().openFileDescriptor(Uri.parse(disc), "r");
            if (file == null) {
                throw new IOException("the provider gave no file");
            }
            return file;
        } catch (SecurityException e) {
            throw new IOException(e);
        }
    }

    /** False when the file was moved, deleted or is on a card that is not there. */
    boolean canOpenDisc() {
        try (ParcelFileDescriptor file = open(context, disc())) {
            return file.getStatSize() != 0;
        } catch (IOException e) {
            return false;
        }
    }

    static String nameOf(Context context, String disc) {
        if (disc.startsWith("content:")) {
            try (Cursor row = context.getContentResolver().query(Uri.parse(disc),
                    new String[] {OpenableColumns.DISPLAY_NAME}, null, null, null)) {
                if (row != null && row.moveToFirst() && !row.isNull(0)) {
                    return row.getString(0);
                }
            } catch (RuntimeException e) {
                return "your file";
            }
            return "your file";
        }
        return new File(disc).getName();
    }

    /** An image that was copied into the app's own folder, which needs no picker. Null when there is none. */
    static String findCopied(Context context) {
        File folder = context.getExternalFilesDir(null);
        File[] files = folder == null ? null : folder.listFiles();
        if (files != null) {
            for (File file : files) {
                if (file.getName().toLowerCase(Locale.ROOT).endsWith(".iso") && file.canRead()) {
                    return file.getPath();
                }
            }
        }
        return null;
    }

    /** The whole file, or null. */
    static byte[] readAll(File file) {
        try {
            return java.nio.file.Files.readAllBytes(file.toPath());
        } catch (IOException e) {
            return null;
        }
    }

    /** The log of the last run, or null. */
    static File lastLog(Context context) {
        File[] files = new File(context.getExternalFilesDir(null), "untamed/logs").listFiles();
        File last = null;
        if (files != null) {
            for (File file : files) {
                if (file.getName().endsWith(".log") && (last == null || file.lastModified() > last.lastModified())) {
                    last = file;
                }
            }
        }
        return last;
    }

    /** There while a game runs, and left behind by one that did not end properly. */
    static File runMark(Context context) {
        return new File(context.getFilesDir(), "running");
    }

    /** Left by a game that ended to be started again. */
    static File restartMark(Context context) {
        return new File(context.getFilesDir(), "restart");
    }

    static File userFolder(Context context) {
        return new File(context.getExternalFilesDir(null), "untamed/user");
    }

    static SaveList saveList(Context context) {
        return new SaveList(userFolder(context));
    }

    /** The number of the save being played. */
    String playingSave() {
        try {
            return saveList(context).playing().id;
        } catch (IOException e) {
            android.util.Log.w("untamed", "the list of saves is not in order", e);
            return "none";
        }
    }

    /** The files of the save being played. */
    static Saves saves(Context context) {
        try {
            SaveList list = saveList(context);
            return list.files(list.playing());
        } catch (IOException e) {
            android.util.Log.w("untamed", "the list of saves is not in order", e);
            return new Saves(userFolder(context));
        }
    }

    static Played played(Context context) {
        return new Played(new File(context.getFilesDir(), "played"));
    }

    static boolean isGameRunning(Context context) {
        for (ActivityManager.RunningAppProcessInfo process : context.getSystemService(ActivityManager.class).getRunningAppProcesses()) {
            if (process.processName.endsWith(":game")) {
                return true;
            }
        }
        return false;
    }

    /** When the player last made a backup of a save, or 0. */
    long lastBackup(String save) {
        return store.getLong(backupOf(save), 0);
    }

    void setLastBackup(String save, long time) {
        store.edit().putLong(backupOf(save), time).commit();
    }

    private static String backupOf(String save) {
        return save.equals(SaveList.FIRST) ? BACKUP : BACKUP + " " + save;
    }
}
