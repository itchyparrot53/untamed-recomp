package com.untamed.recomp;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.os.ParcelFileDescriptor;
import android.os.storage.StorageManager;
import android.os.storage.StorageVolume;
import android.provider.Settings;
import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** The guided setup: one step to a screen, each with its number, one plain sentence and one large button. */
public final class SetupActivity extends Activity {
    private static final int PICK = 1;
    private static final int ACCESS = 2;
    private static final int STEPS = 4;
    private static final String STATE_CHECKED = "checked";
    /** Opens at the build of the game, for a disc that is known already. */
    static final String BUILD = "build";
    /** Opens at the controls, for a game that is set up. */
    static final String CONTROLS = "controls";

    private Prefs prefs;
    private Backdrop backdrop;
    /** What the buttons do. Hidden where every button is only listened to. */
    private View foot;
    private LinearLayout page;
    private ProgressBar bar;
    private TextView padLine;
    private Button padButton;
    private Button touchButton;
    private TextView buildLine;
    private Button buildButton;
    private boolean isChecking;
    private boolean isChecked;
    private boolean isWaitingForPad;
    private DiscSearch search;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = new Prefs(this);
        page = Ui.column(this);
        int side = Ui.dp(this, 32);
        page.setPadding(side, Ui.dp(this, 20), side, Ui.dp(this, 20));
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setFocusable(false);
        scroll.addView(page);
        backdrop = Ui.showPage(this, scroll);
        foot = backdrop.foot;
        isChecked = state != null && state.getBoolean(STATE_CHECKED) && prefs.disc() != null;
        if (getIntent().getBooleanExtra(CONTROLS, false)) {
            showControls();
        } else if (isChecked || prefs.disc() != null && getIntent().getBooleanExtra(BUILD, false)) {
            showBuild();
        } else {
            showDisc(null);
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putBoolean(STATE_CHECKED, isChecked);
    }

    // Step 1

    private void showDisc(String problem) {
        if (problem == null && Environment.isExternalStorageManager()) {
            search();
            return;
        }
        begin("Step 1 of " + STEPS, "Find your disc image",
                "There's no game in this app. It plays your own copy, from the .iso file you made of your MX vs. ATV Untamed disc. The app only "
                        + "reads the file and never changes it.");
        if (problem != null) {
            addProblem(problem);
        }
        String copied = problem == null ? Prefs.findCopied(this) : null;
        if (copied != null) {
            page.addView(Ui.text(this, "Found on this device: " + Prefs.nameOf(this, copied), 15, Ui.WHITE), Ui.wide(this, 10));
            addPrimary("USE THIS FILE", () -> check(copied));
            addSecondary("Choose another file", this::pick);
        } else {
            addPrimary("FIND IT FOR ME", this::askAccess);
            addSecondary("Choose the file myself", this::pick);
        }
        addSecondary("Back to the main screen", this::finish);
        if (copied == null && !Environment.isExternalStorageManager()) {
            page.addView(Ui.text(this, "To find it, the app needs access to all files. Switch that on in the next screen, then come back here. The "
                    + "app only looks for .iso files, and nothing leaves your device. Leave the access on, because the game plays from your .iso.", 13, Ui.QUIET), Ui.wide(this, 12));
        }
    }

    /** Android has no smaller permission that shows an .iso: those for pictures, videos and music leave it out. */
    private void askAccess() {
        if (Environment.isExternalStorageManager()) {
            search();
            return;
        }
        try {
            startActivityForResult(new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:" + getPackageName())), ACCESS);
        } catch (ActivityNotFoundException e) {
            try {
                startActivityForResult(new Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION), ACCESS);
            } catch (ActivityNotFoundException none) {
                showDisc("This device doesn't have a screen for switching that on. Choose the file yourself instead.");
            }
        }
    }

    private void search() {
        if (search != null) {
            return;
        }
        begin("Step 1 of " + STEPS, "Looking for your disc image", "This takes a few seconds, or longer with a large SD card.");
        ProgressBar busy = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        busy.setIndeterminate(true);
        busy.setIndeterminateTintList(ColorStateList.valueOf(Ui.GOLD));
        page.addView(busy, Ui.wide(this, 16));
        TextView line = Ui.text(this, "", 14, Ui.QUIET);
        page.addView(line, Ui.wide(this, 8));
        addSecondary("Choose the file myself", this::pick).requestFocus();
        DiscSearch now = new DiscSearch();
        search = now;
        List<File> roots = new ArrayList<>();
        for (StorageVolume volume : getSystemService(StorageManager.class).getStorageVolumes()) {
            if (volume.getDirectory() != null) {
                roots.add(volume.getDirectory());
            }
        }
        for (File own : getExternalFilesDirs(null)) {
            if (own != null) {
                roots.add(own);
            }
        }
        new Thread(() -> {
            List<DiscSearch.Found> found = now.run(roots, folders -> runOnUiThread(() -> line.setText(folders + " folders checked")));
            runOnUiThread(() -> {
                if (search == now) {
                    search = null;
                    if (!now.isStopped() && !isDestroyed()) {
                        showFound(found);
                    }
                }
            });
        }, "disc search").start();
    }

    private void stopSearch() {
        if (search != null) {
            search.stop();
            search = null;
        }
    }

    private void showFound(List<DiscSearch.Found> all) {
        List<File> right = new ArrayList<>();
        for (DiscSearch.Found found : all) {
            if (found.problem == null) {
                right.add(found.file);
            }
        }
        if (right.isEmpty()) {
            begin("Step 1 of " + STEPS, "No disc image found", "There's no working .iso of MX vs. ATV Untamed on this device. If yours is in a "
                    + ".zip or .7z, unpack it first. If it's still on your PC, copy it to Downloads or to your SD card.");
            for (DiscSearch.Found found : all) {
                addProblem(explain(found.file.getName(), found.file.getPath(), found.problem) + "\n" + placeOf(found.file));
            }
            addPrimary("SEARCH AGAIN", this::search);
            addSecondary("Choose the file myself", this::pick);
        } else if (right.size() == 1) {
            File file = right.get(0);
            begin("Step 1 of " + STEPS, "Is this your disc image?", "This was on your device. It's the right game, and the file is complete.");
            TextView card = Ui.text(this, file.getName() + "\n" + placeOf(file), 16, Ui.WHITE);
            card.setBackground(Ui.card(this));
            int inside = Ui.dp(this, 14);
            card.setPadding(inside, inside, inside, inside);
            page.addView(card, Ui.wide(this, 14));
            addPrimary("YES, USE THIS ONE", () -> check(file.getPath()));
            addSecondary("Choose another file", this::pick);
        } else {
            begin("Step 1 of " + STEPS, "Which one do you want to use?", "There are " + right.size() + " on this device. They're all complete "
                    + "copies of the right game, so pick whichever you like.");
            Button first = null;
            for (File file : right) {
                Button button = addSecondary(file.getName() + "\n" + placeOf(file), () -> check(file.getPath()));
                first = first == null ? button : first;
            }
            first.requestFocus();
            addSecondary("Choose another file", this::pick);
        }
        addSecondary("Back to the main screen", this::finish);
    }

    /** Where a file is, in words, and its size. */
    private String placeOf(File file) {
        StorageVolume volume = getSystemService(StorageManager.class).getStorageVolume(file);
        File top = volume == null ? null : volume.getDirectory();
        String folder = file.getParent();
        if (top != null && folder.startsWith(top.getPath())) {
            folder = folder.substring(top.getPath().length()).replaceFirst("^/", "");
            folder = (volume.isPrimary() ? "This device" : volume.getDescription(this)) + (folder.isEmpty() ? "" : ", " + folder);
        }
        return folder + " · " + String.format(Locale.ROOT, "%.1f GB", file.length() / (double) (1 << 30));
    }

    @Override
    protected void onDestroy() {
        stopSearch();
        super.onDestroy();
    }

    private void pick() {
        // An .iso has no type that every file app agrees on.
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*");
        try {
            startActivityForResult(intent, PICK);
        } catch (ActivityNotFoundException e) {
            showDisc("This device doesn't have a Files app to choose a file with. Copy the .iso into Android/data/" + getPackageName()
                    + "/files from a PC, then open this screen again.");
        }
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request == ACCESS) {
            // This screen of Android's never says what the player chose.
            showDisc(Environment.isExternalStorageManager() ? null : "Access is still off, so the app can't look for the file. You can choose it "
                    + "yourself instead.");
            return;
        }
        if (request != PICK || result != RESULT_OK || data == null || data.getData() == null) {
            return;
        }
        Uri file = data.getData();
        try {
            getContentResolver().takePersistableUriPermission(file, Intent.FLAG_GRANT_READ_URI_PERMISSION);
        } catch (SecurityException e) {
            showDisc("Android won't let the app keep access to files in that folder. Move the .iso to Downloads or your SD card, then choose it "
                    + "there.");
            return;
        }
        check(file.toString());
    }

    // Step 2

    private void check(String disc) {
        if (isChecking) {
            return;
        }
        stopSearch();
        isChecking = true;
        String name = Prefs.nameOf(this, disc);
        begin("Step 2 of " + STEPS, "Checking your disc", "Making sure " + name + " is complete and is the right game.");
        bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setProgressTintList(ColorStateList.valueOf(Ui.GOLD));
        page.addView(bar, Ui.wide(this, 16));
        page.addView(Ui.text(this, "This takes a few seconds.", 14, Ui.QUIET), Ui.wide(this, 8));
        new Thread(() -> {
            String problem = null;
            try (ParcelFileDescriptor file = Prefs.open(this, disc);
                    FileInputStream stream = new FileInputStream(file.getFileDescriptor())) {
                Disc.check(stream.getChannel(), percent -> runOnUiThread(() -> bar.setProgress(percent, true)));
            } catch (Disc.DiscException e) {
                problem = explain(name, disc, e);
            } catch (IOException e) {
                problem = name + " couldn't be read. If it's on an SD card or in the cloud, copy it to this device and try again.";
            }
            String found = problem;
            runOnUiThread(() -> {
                isChecking = false;
                if (isDestroyed()) {
                    return;
                }
                if (found != null) {
                    showDisc(found);
                    return;
                }
                prefs.setDisc(disc, name);
                getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                isChecked = true;
                showBuild();
            });
        }, "disc check").start();
    }

    private String explain(String name, String disc, Disc.DiscException e) {
        android.util.Log.w("untamed", "disc refused: " + e.problem + ", " + e.getMessage());
        String lower = name.toLowerCase(Locale.ROOT);
        switch (e.problem) {
            case NOT_A_DISC:
                if (lower.endsWith(".zip") || lower.endsWith(".7z") || lower.endsWith(".rar")) {
                    return name + " is still packed. Unpack it first, then choose the .iso inside.";
                }
                return name + " isn't an Xbox 360 disc image. The right file ends in .iso and is about 7 to 8 GB.";
            case OTHER_GAME:
                return name + " is an Xbox 360 disc, but not MX vs. ATV Untamed.";
            case OTHER_VERSION:
                return name + " is MX vs. ATV Untamed, but a different release from the one this app was made for, so it won't work.";
            case CUT_SHORT:
                return name + " is incomplete because the copy stopped early. Copy it to this device again, then choose it once more.";
            default:
                return name + " is damaged. Make a new copy from your disc, or copy the file to this device again.";
        }
    }

    // Step 3

    private void showBuild() {
        if (GameBuild.library(this) != null && !BuildService.isRunning()) {
            afterBuild();
            return;
        }
        begin("Step 3 of " + STEPS, "Building the game", "The app now builds the game for this device from your disc. This takes a few minutes and "
                + "only happens once. Your device will get warm, and you can use it for other things while it builds.");
        showBeside(true);
        bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setProgressTintList(ColorStateList.valueOf(Ui.GOLD));
        page.addView(bar, Ui.wide(this, 16));
        buildLine = Ui.text(this, "", 15, Ui.WHITE);
        page.addView(buildLine, Ui.wide(this, 8));
        if (BuildService.isRunning()) {
            buildButton = addSecondary("Pause", BuildService::stop);
        } else {
            if (BuildService.problem() != null) {
                addProblem(BuildService.problem());
            }
            boolean isFresh = !new java.io.File(getFilesDir(), "game-build").exists();
            addPrimary(isFresh ? "BUILD THE GAME" : "CONTINUE BUILDING", this::startBuild);
            addSecondary("Later", this::finish);
            buildButton = null;
        }
        onBuildChanged();
    }

    /** The words at the left and the loading pictures beside them, for the pages where the player waits. */
    private void showBeside(boolean isShown) {
        int side = Ui.dp(this, 32);
        page.setPadding(side, Ui.dp(this, 20), isShown ? getResources().getDisplayMetrics().widthPixels * 57 / 100 : side, Ui.dp(this, 20));
        backdrop.showLoading(isShown);
    }

    private void startBuild() {
        if (prefs.mayAskOnce("notifications")
                && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            // Only for the progress in the status bar: the build does not wait for the answer.
            requestPermissions(new String[] {android.Manifest.permission.POST_NOTIFICATIONS}, 0);
        }
        BuildService.start(this);
        buildLine.setText("Starting…");
    }

    private void onBuildChanged() {
        if (buildLine == null) {
            return;
        }
        if (BuildService.isRunning() != (buildButton != null)) {
            showBuild();
            return;
        }
        GameBuild.Progress now = BuildService.progress();
        if (now != null && BuildService.isRunning()) {
            bar.setProgress(now.percent, true);
            String left = now.left < 0 ? "" : now.left < 60 ? " · less than a minute left" : " · about " + (now.left + 30) / 60 + " min left";
            buildLine.setText(now.what + left);
        }
    }

    private void afterBuild() {
        // Those who only had to build it again know their controls.
        if (prefs.isReady()) {
            showReady();
        } else {
            showControls();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        BuildService.watch(this::onBuildChanged);
        if (buildLine != null) {
            showBuild();
        }
    }

    @Override
    protected void onPause() {
        BuildService.watch(null);
        super.onPause();
    }

    // Step 4

    private void showControls() {
        boolean isAlone = getIntent().getBooleanExtra(CONTROLS, false);
        boolean isTouch = prefs.isOn(Prefs.TOUCH);
        begin(isAlone ? "Controls" : "Step 4 of " + STEPS, "Choose your controls",
                "If you have a controller, press any button to check that it works. Use the right trigger to accelerate, the left trigger to brake "
                        + "and the left stick to steer. If you don't have one, you can play with buttons on the screen.");
        padLine = Ui.text(this, "Press a button on your controller…", 16, Ui.WHITE);
        padLine.setBackground(Ui.card(this));
        int inside = Ui.dp(this, 14);
        padLine.setPadding(inside, inside, inside, inside);
        page.addView(padLine, Ui.wide(this, 14));
        touchButton = addSecondary(isTouch ? "Turn off on-screen controls" : "Use on-screen controls", () -> {
            prefs.setOn(Prefs.TOUCH, !isTouch);
            finishSetup();
        });
        padButton = addSecondary(isAlone ? "Back to the main screen" : "Skip this", this::finishSetup);
        isWaitingForPad = true;
        foot.setVisibility(View.INVISIBLE);
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (isWaitingForPad && KeyEvent.isGamepadButton(event.getKeyCode())) {
            if (event.getAction() == KeyEvent.ACTION_UP) {
                hear(event.getDevice(), KeyEvent.keyCodeToString(event.getKeyCode()).replace("KEYCODE_BUTTON_", ""));
            }
            return true;
        }
        return super.dispatchKeyEvent(event);
    }

    @Override
    public boolean dispatchGenericMotionEvent(android.view.MotionEvent event) {
        // Triggers are axes on most controllers.
        if (isWaitingForPad && event.isFromSource(InputDevice.SOURCE_JOYSTICK)) {
            float right = Math.max(event.getAxisValue(android.view.MotionEvent.AXIS_RTRIGGER),
                    event.getAxisValue(android.view.MotionEvent.AXIS_GAS));
            float left = Math.max(event.getAxisValue(android.view.MotionEvent.AXIS_LTRIGGER),
                    event.getAxisValue(android.view.MotionEvent.AXIS_BRAKE));
            if (right > 0.5f || left > 0.5f) {
                hear(event.getDevice(), right > left ? "right trigger" : "left trigger");
                return true;
            }
        }
        return super.dispatchGenericMotionEvent(event);
    }

    private void hear(InputDevice device, String button) {
        isWaitingForPad = false;
        padLine.setText("✓  " + (device == null ? "Controller" : device.getName()) + " works: " + button);
        page.removeView(padButton);
        page.removeView(touchButton);
        addPrimary("CONTINUE", this::finishSetup);
    }

    private void finishSetup() {
        isWaitingForPad = false;
        if (getIntent().getBooleanExtra(CONTROLS, false)) {
            finish();
            return;
        }
        prefs.setReady(true);
        showReady();
    }

    private void showReady() {
        begin("Done", "Ready to play",
                "Leave your .iso file where it is, because the game plays from it. The first start and each new track may stutter a little while "
                        + "the graphics are prepared. That only happens once.");
        showBeside(true);
        addPrimary("PLAY", () -> {
            startActivity(new Intent(this, GameActivity.class));
            finish();
        });
        addSecondary("Back to the main screen", this::finish);
    }

    // The parts of a page

    private void begin(String step, String title, String sentence) {
        isWaitingForPad = false;
        foot.setVisibility(View.VISIBLE);
        showBeside(false);
        buildLine = null;
        page.removeAllViews();
        page.addView(Ui.label(this, step));
        page.addView(Ui.heading(this, title), Ui.wide(this, 2));
        page.addView(Ui.text(this, sentence, 15, Ui.TEXT), Ui.wide(this, 6));
    }

    private void addProblem(String what) {
        TextView view = Ui.text(this, what, 15, Ui.WARNING);
        view.setBackground(Ui.card(this));
        int inside = Ui.dp(this, 12);
        view.setPadding(inside, inside, inside, inside);
        view.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        page.addView(view, Ui.wide(this, 12));
    }

    private void addPrimary(String what, Runnable action) {
        Button button = Ui.primary(this, what, action);
        page.addView(button, Ui.wide(this, 16));
        button.requestFocus();
    }

    private Button addSecondary(String what, Runnable action) {
        Button button = Ui.secondary(this, what, action);
        page.addView(button, Ui.wide(this, 8));
        return button;
    }

    @Override
    public void onBackPressed() {
        if (!isChecking) {
            super.onBackPressed();
        }
    }
}
