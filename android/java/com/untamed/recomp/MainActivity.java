package com.untamed.recomp;

import android.app.Activity;
import android.app.ActivityManager;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.time.ZoneId;
import java.util.Locale;

/**
 * The main screen. Left: the one large button, which is Play once the game is set up and the guided
 * setup until then, a line of status and the game's own entries. Right: a card about the chosen
 * entry, then help and settings.
 */
public final class MainActivity extends Activity {
    private Prefs prefs;
    private Backdrop backdrop;
    private Button play;
    private TextView status;
    private String state = "";
    private Button disc;
    private Button cheats;
    private Button saves;
    private Button update;
    private boolean isDiscLost;
    private boolean isBuilt;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = new Prefs(this);
        backdrop = new Backdrop(this, true);
        // All words stand in the dark left of the bike, and the footer on the bar (Backdrop.drawFoot).
        LinearLayout words = Ui.column(this);
        int side = Ui.dp(this, 24);
        words.setPadding(side, Ui.dp(this, 14), 0, 0);
        words.addView(createName());
        words.addView(createTop(), Ui.wide(this, 10));
        LinearLayout columns = Ui.row(this);
        columns.setGravity(Gravity.TOP);
        columns.addView(createLeft(), part(1.06f, 0));
        columns.addView(createRight(), part(1, 14));
        words.addView(columns, Ui.wide(this, 4));
        LinearLayout across = Ui.row(this);
        across.addView(scroll(words), part(0.45f, 0));
        across.addView(new View(this), part(0.55f, 0));
        LinearLayout screen = Ui.column(this);
        screen.addView(across, new LinearLayout.LayoutParams(Ui.MATCH, 0, 1 - Backdrop.FOOT));
        screen.addView(createFooter(), new LinearLayout.LayoutParams(Ui.MATCH, 0, Backdrop.FOOT));
        backdrop.addView(screen, Ui.MATCH, Ui.MATCH);
        Ui.show(this, backdrop);
        play.requestFocus();
    }

    private LinearLayout.LayoutParams part(float weight, float start) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, Ui.MATCH, weight);
        params.setMarginStart(Ui.dp(this, start));
        return params;
    }

    private ScrollView scroll(View content) {
        ScrollView view = new ScrollView(this);
        view.setFocusable(false);
        view.setVerticalScrollBarEnabled(false);
        view.addView(content);
        return view;
    }

    private View createTop() {
        LinearLayout column = Ui.column(this);
        play = Ui.primary(this, "", this::pressPlay);
        play.setOnFocusChangeListener((view, focused) -> {
            if (focused) {
                status.setText(state);
            }
        });
        column.addView(play, Ui.wide(this, 0));
        // What the game's state is, or what the chosen entry does. Room for three lines, so that nothing jumps.
        status = Ui.text(this, "", 13, Ui.TEXT);
        status.setPadding(Ui.dp(this, 4), 0, 0, 0);
        status.setMinHeight(Ui.dp(this, 52));
        column.addView(status, Ui.wide(this, 8));
        return column;
    }

    private View createLeft() {
        LinearLayout column = Ui.column(this);
        column.addView(Ui.label(this, "Your game"), Ui.wide(this, 0));
        disc = addEntry(column, "Disc image", "", () -> open(SetupActivity.class));
        addEntry(column, "Controls",
                "Right trigger: gas. Left trigger: brake. Left stick: steer. No controller? Press to use controls on the screen. "
                        + "Back, or Select and Start together, opens the menu in the game.",
                () -> startActivity(new Intent(this, SetupActivity.class).putExtra(SetupActivity.CONTROLS, true)));
        saves = addEntry(column, "Saves", "", () -> open(SavesActivity.class));
        cheats = addEntry(column, "Cheats", "Own everything in the shop, all the money you need, hidden gold vehicles, and the game's own four cheat codes.",
                () -> open(CheatsActivity.class));
        return column;
    }

    private View createRight() {
        LinearLayout column = Ui.column(this);
        column.addView(Ui.label(this, "Help and settings"), Ui.wide(this, 0));
        addEntry(column, "Settings", "Quality, picture, graphics driver, sound and controller. Changes count from the next start of the game.",
                () -> open(SettingsActivity.class));
        addEntry(column, "Game logs", "What the game wrote during its last run, and the support pack: one zip to send when something goes wrong.",
                () -> open(LogActivity.class));
        addEntry(column, "Licences", "Whose work is in this app, and under which licences.", () -> open(LicencesActivity.class));
        update = addEntry(column, "Update", "", () -> Updates.recommend(this, Updates.newer(this, prefs)));
        addEntry(column, "Quit", "Closes the launcher.", this::finishAndRemoveTask);
        return column;
    }

    private View createName() {
        LinearLayout row = Ui.row(this);
        row.addView(Ui.heading(this, "Untamed"));
        TextView kind = Ui.heading(this, "Recompiled");
        kind.setTextColor(Ui.GOLD);
        kind.setPadding(Ui.dp(this, 9), 0, 0, 0);
        row.addView(kind);
        return row;
    }

    private View createFooter() {
        LinearLayout row = Ui.row(this);
        int side = Ui.dp(this, 24);
        row.setPadding(side, 0, side, 0);
        ActivityManager.MemoryInfo memory = new ActivityManager.MemoryInfo();
        getSystemService(ActivityManager.class).getMemoryInfo(memory);
        String device = String.format(Locale.ROOT, "%s%s · Android %s · %d GB · Version %s\nUnofficial. Not affiliated with THQ Nordic or Microsoft.",
                Build.MODEL.startsWith(Build.MANUFACTURER) ? "" : Build.MANUFACTURER + " ", Build.MODEL, Build.VERSION.RELEASE, Math.round(memory.totalMem / 1e9), Updates.installed(this));
        row.addView(Ui.text(this, device, 10, Ui.QUIET), new LinearLayout.LayoutParams(0, Ui.WRAP, 1));
        row.addView(Ui.hint(this, "B", "Quit", this::finishAndRemoveTask));
        row.addView(Ui.hint(this, "A", "Select", null));
        return row;
    }

    /** An entry tells about itself in the card when it is chosen, and does its action when it is pressed. */
    private Button addEntry(LinearLayout column, String name, String about, Runnable action) {
        Button entry = Ui.entry(this, name, () -> { });
        entry.setTag(about);
        entry.setOnClickListener(view -> {
            Clicks.press(this);
            status.setText((String) view.getTag());
            if (action != null) {
                action.run();
            }
        });
        entry.setOnFocusChangeListener((view, focused) -> {
            if (focused) {
                status.setText((String) view.getTag());
            }
        });
        column.addView(entry, Ui.wide(this, 2));
        return entry;
    }

    private void open(Class<? extends Activity> screen) {
        startActivity(new Intent(this, screen));
    }

    @Override
    protected void onResume() {
        super.onResume();
        // The game's menu may have changed settings.
        prefs = new Prefs(this);
        BuildService.watch(this::refresh);
        refresh();
        considerLastRun();
        restartGame();
        showUpdate();
        Updates.lookNowAndThen(this, prefs, this::showUpdate);
    }

    /** An entry for as long as there is a newer version, and one question for each. */
    private void showUpdate() {
        String newer = Updates.newer(this, prefs);
        update.setVisibility(newer == null ? View.GONE : View.VISIBLE);
        if (newer != null) {
            update.setText("Update to " + newer);
            update.setTag("Version " + newer + " is out. You have " + Updates.installed(this) + ". Press to download it.");
            if (!Prefs.restartMark(this).exists() && !Prefs.isGameRunning(this) && prefs.mayAskOnce("update " + newer)) {
                Updates.recommend(this, newer);
            }
        }
    }

    /** Starts the game again if its menu asked for that, once the last one is gone. */
    private void restartGame() {
        if (Prefs.restartMark(this).exists() && !Prefs.isGameRunning(this)) {
            Prefs.restartMark(this).delete();
            pressPlay();
        } else if (Prefs.restartMark(this).exists()) {
            play.postDelayed(this::restartGame, 200);
        }
    }

    @Override
    protected void onPause() {
        BuildService.watch(null);
        backdrop.setMoving(false, prefs.isOn(Prefs.MOVING));
        super.onPause();
    }

    /** The build makes the device warm enough. */
    private void moveBackdrop() {
        backdrop.setMoving(!BuildService.isRunning(), prefs.isOn(Prefs.MOVING));
    }

    private void refresh() {
        boolean ready = prefs.isReady();
        isDiscLost = ready && !prefs.canOpenDisc();
        isBuilt = GameBuild.library(this) != null;
        String name = prefs.discName();
        if (!hasGraphics()) {
            play.setText("NOT SUPPORTED");
            play.setEnabled(false);
            state = "This device's graphics chip has no Vulkan 1.1, which the game needs.";
        } else if (isDiscLost) {
            play.setText("FIND YOUR DISC IMAGE");
            // A path came from the search, which had the access to all files.
            state = !prefs.disc().startsWith("content:") && !Environment.isExternalStorageManager()
                    ? "The app may no longer read " + name + ". Press the button to give it access to files again, or choose the file yourself."
                    : name + " is not where it was. Put it back, or press the button to find it again.";
        } else if (ready && BuildService.isRunning()) {
            GameBuild.Progress now = BuildService.progress();
            play.setText("BUILDING…");
            state = "The game is being built for this device" + (now == null ? "." : ", " + now.percent + " %. ") + "You can leave the app meanwhile.";
        } else if (ready && !isBuilt) {
            play.setText("BUILD THE GAME");
            state = "This version of the app has to build the game from your disc once. It takes some minutes.";
        } else if (ready) {
            play.setText("PLAY");
            state = tellPlayed(name);
        } else {
            play.setText("SET UP THE GAME");
            state = "Your disc image holds the game, this app holds none of it. Four short steps, and you need the .iso file of your own disc.";
        }
        disc.setVisibility(ready ? View.VISIBLE : View.GONE);
        cheats.setVisibility(ready ? View.VISIBLE : View.GONE);
        disc.setTag("The game plays from " + name + ". It is only read, so keep it where it is. Press to choose another file or to check it again.");
        saves.setTag(tellSaves());
        status.setText(state);
        moveBackdrop();
    }

    private String tellPlayed(String name) {
        Played played = Prefs.played(this);
        if (!played.isKnown() || Prefs.isGameRunning(this)) {
            return "Ready. Playing from " + name + ".";
        }
        return "Last played " + played.when(System.currentTimeMillis(), ZoneId.systemDefault()) + ", " + played.length() + " in all.\n"
                + (played.isEnded() ? "Playing from " + name + "." : "The last run stopped by itself. Game logs says more.");
    }

    private String tellSaves() {
        long now = System.currentTimeMillis();
        long saved = Prefs.saves(this).lastSaved();
        if (saved == 0) {
            return "The game saves by itself on this device. There is no save yet. Press to bring one back from a backup.";
        }
        long backup = prefs.lastBackup();
        return "Last saved " + Played.day(saved, now, ZoneId.systemDefault()) + ". " + (backup == 0 ? "No backup yet: uninstalling the app would delete your progress. Press to make one."
                : "Last backup " + Played.day(backup, now, ZoneId.systemDefault()) + (backup < saved ? ", so it is older than your save." : ".") + " Press to back up or restore.");
    }

    private boolean hasGraphics() {
        return getPackageManager().hasSystemFeature(PackageManager.FEATURE_VULKAN_HARDWARE_VERSION, 0x401000);
    }

    private void pressPlay() {
        if (prefs.isReady() && !isDiscLost) {
            if (isBuilt && !BuildService.isRunning()) {
                // A look at the lights and the flame on the way.
                backdrop.rev();
                play.postDelayed(() -> startActivity(new Intent(this, GameActivity.class)), 380);
            } else {
                startActivity(new Intent(this, SetupActivity.class).putExtra(SetupActivity.BUILD, true));
            }
        } else {
            open(SetupActivity.class);
        }
    }

    /** Says so when the game went away without being asked to. */
    private void considerLastRun() {
        if (!Prefs.runMark(this).exists() || Prefs.isGameRunning(this)) {
            return;
        }
        Prefs.runMark(this).delete();
        Ui.Answer pack = new Ui.Answer("Make a support pack", () -> open(SupportActivity.class));
        Ui.Answer driver = new Ui.Answer("Use the phone's graphics driver", () -> prefs.setDriver(Drivers.SYSTEM));
        Ui.Answer close = new Ui.Answer("Close", null);
        String sentence = "Your last save is still there. A support pack says what happened, and is what to share when you report it.";
        if (prefs.driver().isEmpty()) {
            Ui.ask(this, "The game stopped by itself", sentence, pack, close);
        } else {
            Ui.ask(this, "The game stopped by itself", sentence, pack, driver, close);
        }
    }
}
