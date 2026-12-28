package com.untamed.recomp;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.net.Uri;
import android.os.Bundle;
import android.os.ParcelFileDescriptor;
import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import java.io.FileInputStream;
import java.io.IOException;
import java.util.Locale;

/** The guided setup: one step to a screen, each with its number, one plain sentence and one large button. */
public final class SetupActivity extends Activity {
    private static final int PICK = 1;
    private static final int STEPS = 4;
    private static final String STATE_CHECKED = "checked";
    /** Opens at the build of the game, for a disc that is known already. */
    static final String BUILD = "build";

    private Prefs prefs;
    private Backdrop backdrop;
    private LinearLayout page;
    private ProgressBar bar;
    private TextView padLine;
    private Button padButton;
    private TextView buildLine;
    private Button buildButton;
    private boolean isChecking;
    private boolean isChecked;
    private boolean isWaitingForPad;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = new Prefs(this);
        backdrop = new Backdrop(this, false);
        page = Ui.column(this);
        int side = Ui.dp(this, 32);
        page.setPadding(side, Ui.dp(this, 20), side, Ui.dp(this, 20));
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setFocusable(false);
        scroll.addView(page);
        backdrop.addView(scroll, Ui.MATCH, Ui.MATCH);
        Ui.show(this, backdrop);
        isChecked = state != null && state.getBoolean(STATE_CHECKED) && prefs.disc() != null;
        if (isChecked || prefs.disc() != null && getIntent().getBooleanExtra(BUILD, false)) {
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
        begin("Step 1 of " + STEPS, "Pick your disc image",
                "This app contains no game. It plays your own copy: the .iso file you made from your MX vs. ATV Untamed disc. "
                        + "Look in Downloads or on the SD card. The file is only read, never changed.");
        if (problem != null) {
            addProblem(problem);
        }
        String copied = problem == null ? Prefs.findCopied(this) : null;
        if (copied != null) {
            page.addView(Ui.text(this, "Found on this device: " + Prefs.nameOf(this, copied), 15, Ui.WHITE), Ui.wide(this, 10));
            addPrimary("USE THIS FILE", () -> check(copied));
            addSecondary("Choose another file", this::pick);
        } else {
            addPrimary(problem == null ? "CHOOSE THE FILE" : "CHOOSE ANOTHER FILE", this::pick);
        }
        addSecondary("Back to the main screen", this::finish);
    }

    private void pick() {
        // An .iso has no type that every file app agrees on.
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*");
        try {
            startActivityForResult(intent, PICK);
        } catch (ActivityNotFoundException e) {
            showDisc("This device has no Files app to choose with. Copy the .iso into Android/data/" + getPackageName()
                    + "/files from a PC, then open this screen again.");
        }
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request != PICK || result != RESULT_OK || data == null || data.getData() == null) {
            return;
        }
        Uri file = data.getData();
        try {
            getContentResolver().takePersistableUriPermission(file, Intent.FLAG_GRANT_READ_URI_PERMISSION);
        } catch (SecurityException e) {
            showDisc("Android gives no lasting access to files in that place. Move the .iso to Downloads or the SD card and choose it there.");
            return;
        }
        check(file.toString());
    }

    // Step 2

    private void check(String disc) {
        if (isChecking) {
            return;
        }
        isChecking = true;
        String name = Prefs.nameOf(this, disc);
        begin("Step 2 of " + STEPS, "Checking your disc", "Making sure that " + name + " is whole and is the right game.");
        bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setProgressTintList(ColorStateList.valueOf(Ui.GOLD));
        page.addView(bar, Ui.wide(this, 16));
        page.addView(Ui.text(this, "This takes a few seconds.", 14, Ui.QUIET), Ui.wide(this, 8));
        new Thread(() -> {
            String problem = null;
            try (ParcelFileDescriptor file = Prefs.open(this, disc);
                    FileInputStream stream = new FileInputStream(file.getFileDescriptor())) {
                Disc checked = Disc.check(stream.getChannel(), percent -> runOnUiThread(() -> bar.setProgress(percent, true)));
                Prefs.keepPictures(this, checked);
            } catch (Disc.DiscException e) {
                problem = explain(name, disc, e);
            } catch (IOException e) {
                problem = name + " could not be read. If it is on an SD card or in the cloud, copy it to this device and try again.";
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
                backdrop.loadArt();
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
                    return name + " is packed. Unpack it first, then choose the .iso that was inside.";
                }
                return name + " is not an Xbox 360 disc image. The right file ends in .iso and is about 7 to 8 GB.";
            case OTHER_GAME:
                return name + " is an Xbox 360 disc, but not MX vs. ATV Untamed.";
            case OTHER_VERSION:
                return name + " is MX vs. ATV Untamed, but another release than the one this app was made from, "
                        + "so it would not run. The app has to be built again from that disc.";
            case CUT_SHORT:
                return name + " is not whole: the copy stopped early. Copy it to this device again and choose it once more.";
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
        begin("Step 3 of " + STEPS, "Building the game", "This app holds no game code. It now makes the game for this device from your disc. "
                + "That takes some minutes and happens once. The device gets warm. You can do something else meanwhile.");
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
            addPrimary(isFresh ? "BUILD THE GAME" : "GO ON BUILDING", this::startBuild);
            addSecondary("Later", this::finish);
            buildButton = null;
        }
        onBuildChanged();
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
        begin("Step 4 of " + STEPS, "Try your controls",
                "The game is built. Press any button on your controller, so you know that the game will hear it. "
                        + "The right trigger is the gas, the left trigger the brake, and the left stick steers.");
        padLine = Ui.text(this, "Waiting for a button…", 16, Ui.WHITE);
        padLine.setBackground(Ui.card(this));
        int inside = Ui.dp(this, 14);
        padLine.setPadding(inside, inside, inside, inside);
        page.addView(padLine, Ui.wide(this, 14));
        padButton = addSecondary("Skip this", this::finishSetup);
        isWaitingForPad = true;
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
        addPrimary("CONTINUE", this::finishSetup);
    }

    private void finishSetup() {
        isWaitingForPad = false;
        prefs.setReady(true);
        showReady();
    }

    private void showReady() {
        begin("Done", "Ready to play",
                "Keep your .iso file where it is: the game plays from it. The first start and each new track may stutter "
                        + "a little while the graphics are prepared. That happens once.");
        addPrimary("PLAY", () -> {
            startActivity(new Intent(this, GameActivity.class));
            finish();
        });
        addSecondary("Back to the main screen", this::finish);
    }

    // The parts of a page

    private void begin(String step, String title, String sentence) {
        isWaitingForPad = false;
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
