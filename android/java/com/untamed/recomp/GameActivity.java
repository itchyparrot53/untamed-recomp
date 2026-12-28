package com.untamed.recomp;

import android.app.AlertDialog;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.Process;
import android.system.ErrnoException;
import android.system.Os;
import android.util.Log;
import android.view.KeyEvent;
import android.view.Gravity;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.TextView;
import dev.rexglue.app.ReXActivity;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** The game, in a process of its own: ending the process is the one sure way to end the game. */
public final class GameActivity extends ReXActivity {
    private final Handler handler = new Handler(Looper.getMainLooper());
    private static final String TEST_PAD = "test-pad.txt";
    private TextView counter;
    private AlertDialog leaving;

    @Override
    protected void onCreate(Bundle state) {
        try {
            Prefs.runMark(this).createNewFile();
        } catch (IOException e) {
            Log.w("untamed", "no run mark", e);
        }
        try {
            // Read by port/src/phone_waits.cpp.
            Os.setenv("UNTAMED_MAX_FPS", String.valueOf(new Prefs(this).limit()), true);
            Os.setenv("UNTAMED_PLACE_THREADS", new Prefs(this).isOn(Prefs.FAST) ? "1" : "0", true);
            File pad = new File(getExternalFilesDir(null), TEST_PAD);
            if (isForTests() && pad.exists()) {
                // For tests over adb (scripts/thor.py): a controller that a file moves, and lines about the menus.
                Os.setenv("UNTAMED_TEST_PAD", pad.getPath(), true);
                Os.setenv("UNTAMED_TRACE_UI", "1", true);
            }
            // Read by port/src/cheats.cpp.
            Os.setenv("UNTAMED_CHEATS", Cheats.chosen(new Prefs(this)), true);
            Os.setenv("UNTAMED_CHEATS_REPORT", Cheats.report(this).getPath(), true);
            Cheats.keepSave(this, new Prefs(this));
            Os.setenv("UNTAMED_REPORT", String.valueOf(Prefs.REPORT_SECONDS), true);
        } catch (ErrnoException e) {
            Log.w("untamed", "no frame limit", e);
        }
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().setDecorFitsSystemWindows(false);
        watchBars();
        if (new Prefs(this).isOn(Prefs.FRAME_RATE)) {
            counter = Ui.text(this, "", 14, Ui.WHITE);
            counter.setTypeface(Ui.wordsBold(this));
            counter.setBackgroundColor(0x90000000);
            int inside = Ui.dp(this, 6);
            counter.setPadding(inside, inside / 3, inside, inside / 3);
            addContentView(counter, new FrameLayout.LayoutParams(Ui.WRAP, Ui.WRAP, Gravity.TOP | Gravity.CENTER_HORIZONTAL));
            handler.post(this::count);
        }
    }

    /**
     * Hides the status bar and the back, home and recents bar. A swipe from the edge shows them for a moment. SDL
     * hides them only once, with a call that Android 11 replaced, and they come back after dialogs and app switches.
     */
    private void hideBars() {
        WindowInsetsController bars = getWindow().getInsetsController();
        if (bars != null) {
            bars.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            bars.hide(WindowInsets.Type.systemBars());
        }
    }

    private void watchBars() {
        WindowInsets insets = getWindow().getDecorView().getRootWindowInsets();
        if (insets == null || insets.isVisible(WindowInsets.Type.navigationBars())
                || insets.isVisible(WindowInsets.Type.statusBars())) {
            hideBars();
        }
        handler.postDelayed(this::watchBars, 2000);
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) {
            hideBars();
        }
    }

    private void count() {
        float rate = 0;
        try {
            rate = frameRate();
        } catch (UnsatisfiedLinkError e) {
            Log.w("untamed", "the game library is not loaded", e);
        }
        counter.setText(rate > 0 ? String.format(Locale.ROOT, "%.0f fps", rate) : "…");
        handler.postDelayed(this::count, 500);
    }

    /** Frames per second over the last second, 0 until the game draws. */
    private static native float frameRate();

    /** The game's window takes every key, so Back is caught before it. */
    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        // A controller's B that nobody handled arrives as a Back of this kind, and is no wish to leave.
        if (event.getKeyCode() == KeyEvent.KEYCODE_BACK && (event.getFlags() & KeyEvent.FLAG_FALLBACK) == 0) {
            if (event.getAction() == KeyEvent.ACTION_UP && !event.isCanceled() && (leaving == null || !leaving.isShowing())) {
                onBackPressed();
            }
            return true;
        }
        return super.dispatchKeyEvent(event);
    }

    @Override
    public void onBackPressed() {
        leaving = Ui.ask(new AlertDialog.Builder(this, R.style.Question)
                .setTitle("Leave the game?")
                .setMessage("A race you are in is lost. What the game has saved is kept.")
                .setPositiveButton("Leave", (dialog, which) -> {
                    Prefs.runMark(this).delete();
                    finish();
                })
                .setNegativeButton("Keep playing", null));
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
        Process.killProcess(Process.myPid());
    }

    /** Only a build packed with build-apk.ps1 -Dev listens to test files. */
    private boolean isForTests() {
        return (getApplicationInfo().flags & android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0;
    }

    /** The game's library was built on this device, and stands in the app's own folder. */
    @Override
    public void loadLibraries() {
        File library = GameBuild.library(this);
        if (library == null) {
            throw new UnsatisfiedLinkError("the game is not built yet");
        }
        System.load(library.getPath());
        super.loadLibraries();
    }

    @Override
    protected String getMainSharedObject() {
        File library = GameBuild.library(this);
        return library == null ? "" : library.getPath();
    }

    @Override
    protected String[] getArguments() {
        List<String> list = new ArrayList<>(new Prefs(this).arguments());
        byte[] extra = Prefs.readAll(new File(getExternalFilesDir(null), "test-args.txt"));
        if (isForTests() && extra != null && new File(getExternalFilesDir(null), TEST_PAD).exists()) {
            for (String word : new String(extra, StandardCharsets.UTF_8).trim().split("\\s+")) {
                if (!word.isEmpty()) {
                    list.add(word);
                }
            }
        }
        return list.toArray(new String[0]);
    }
}
