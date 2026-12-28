package com.untamed.recomp;

import android.app.Activity;
import android.app.ActivityManager;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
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
    private View cheats;
    private final Button[] cheatButtons = new Button[Cheats.values().length];
    private boolean isDiscLost;
    private boolean isBuilt;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = new Prefs(this);
        backdrop = new Backdrop(this, true);
        // All words stand on the steel left of the red shard, and the footer on the strip (Backdrop.drawScene).
        LinearLayout words = Ui.column(this);
        int side = Ui.dp(this, 24);
        words.setPadding(side, Ui.dp(this, 14), 0, 0);
        words.addView(createTop());
        LinearLayout columns = Ui.row(this);
        columns.setGravity(Gravity.TOP);
        columns.addView(createLeft(), part(1.06f, 0));
        columns.addView(createRight(), part(1, 14));
        words.addView(columns, Ui.wide(this, 4));
        LinearLayout across = Ui.row(this);
        across.addView(scroll(words), part(0.525f, 0));
        across.addView(new View(this), part(0.475f, 0));
        LinearLayout screen = Ui.column(this);
        screen.addView(across, new LinearLayout.LayoutParams(Ui.MATCH, 0, 1 - Backdrop.STRIP));
        screen.addView(createFooter(), new LinearLayout.LayoutParams(Ui.MATCH, 0, Backdrop.STRIP));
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
        play.setMinHeight(Ui.dp(this, 82));
        play.setTextSize(24);
        play.setOnFocusChangeListener((view, focused) -> {
            if (focused) {
                status.setText(state);
            }
        });
        column.addView(play, Ui.wide(this, 0));
        // What the game's state is, or what the chosen entry does. Room for three lines, so that nothing jumps.
        status = Ui.text(this, "", 13, Ui.TEXT);
        status.setPadding(Ui.dp(this, 4), 0, 0, 0);
        status.setMinHeight(Ui.dp(this, 58));
        column.addView(status, Ui.wide(this, 8));
        return column;
    }

    private View createLeft() {
        LinearLayout column = Ui.column(this);
        column.addView(Ui.label(this, "Your game"), Ui.wide(this, 0));
        disc = addEntry(column, "Disc image", "", () -> open(SetupActivity.class));
        addEntry(column, "Controls",
                "Right trigger: gas. Left trigger: brake. Left stick: steer. Start: pause. The game lists the other buttons under "
                        + "Options. There are no touch controls: use the built-in ones or a Bluetooth controller.", null);
        addEntry(column, "Saves",
                "The game saves by itself on this device, in the app's own folder. An update of this app keeps your saves. "
                        + "Uninstalling the app deletes them.", null);
        cheats = createCheats();
        column.addView(cheats, Ui.wide(this, 8));
        return column;
    }

    /** The game's cheat codes as switches, two in a row. */
    private View createCheats() {
        LinearLayout column = Ui.column(this);
        column.addView(Ui.label(this, "Cheats"), Ui.wide(this, 0));
        LinearLayout row = null;
        for (Cheats cheat : Cheats.values()) {
            int at = cheat.ordinal();
            if (at % 2 == 0) {
                row = Ui.row(this);
                column.addView(row, Ui.wide(this, 5));
            }
            Button button = Ui.secondary(this, cheat.title, () -> {
                if (!cheat.isOwned(this)) {
                    cheat.choose(prefs, !cheat.isChosen(prefs));
                }
                showCheats();
                status.setText(cheat.about(this, prefs));
            });
            button.setTextSize(12);
            button.setPadding(0, 0, 0, 0);
            button.setMinHeight(Ui.dp(this, 36));
            button.setOnFocusChangeListener((view, focused) -> {
                if (focused) {
                    status.setText(cheat.about(this, prefs));
                }
            });
            cheatButtons[at] = button;
            LinearLayout.LayoutParams half = new LinearLayout.LayoutParams(0, Ui.WRAP, 1);
            half.setMarginStart(at % 2 == 0 ? 0 : Ui.dp(this, 5));
            row.addView(button, half);
        }
        return column;
    }

    private void showCheats() {
        for (Cheats cheat : Cheats.values()) {
            boolean on = cheat.isOwned(this) || cheat.isChosen(prefs);
            Button button = cheatButtons[cheat.ordinal()];
            button.setText(on ? "✓ " + cheat.title : cheat.title);
            Ui.choose(button, on);
        }
    }

    private View createRight() {
        LinearLayout column = Ui.column(this);
        column.addView(Ui.label(this, "Help and settings"), Ui.wide(this, 0));
        addEntry(column, "Settings", "Picture, sound and controller. Changes count from the next start of the game.",
                () -> open(SettingsActivity.class));
        addEntry(column, "Graphics driver", "The phone's own driver, or a Turnip driver, which can be much faster on Adreno chips.",
                () -> open(DriverActivity.class));
        addEntry(column, "Game log", "What the game wrote during its last run. This is what helps when something goes wrong.",
                () -> open(LogActivity.class));
        addEntry(column, "Licences", "Whose work is in this app, and under which licences.", () -> open(LicencesActivity.class));
        addEntry(column, "Quit", "Closes the launcher.", this::finishAndRemoveTask);
        return column;
    }

    private View createFooter() {
        LinearLayout row = Ui.row(this);
        int side = Ui.dp(this, 24);
        row.setPadding(side, 0, side, 0);
        ActivityManager.MemoryInfo memory = new ActivityManager.MemoryInfo();
        getSystemService(ActivityManager.class).getMemoryInfo(memory);
        String device = String.format(Locale.ROOT, "%s%s · Android %s · %d GB\nUnofficial. Not affiliated with THQ Nordic or Microsoft.",
                Build.MODEL.startsWith(Build.MANUFACTURER) ? "" : Build.MANUFACTURER + " ", Build.MODEL, Build.VERSION.RELEASE, Math.round(memory.totalMem / 1e9));
        row.addView(Ui.text(this, device, 10, Ui.WHITE), new LinearLayout.LayoutParams(0, Ui.WRAP, 1));
        TextView name = Ui.text(this, "UNTAMED", 22, Ui.GOLD_LIGHT);
        name.setTypeface(Ui.heavy(this));
        name.setLetterSpacing(0.06f);
        name.setShadowLayer(1, 0, Ui.dp(this, 1.5f), 0xFF000000);
        row.addView(name);
        TextView kind = Ui.text(this, "RECOMPILED\n" + version(), 9, Ui.WHITE);
        kind.setTypeface(Ui.slanted(this));
        kind.setLetterSpacing(0.12f);
        kind.setPadding(Ui.dp(this, 12), 0, 0, 0);
        row.addView(kind);
        return row;
    }

    private String version() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (PackageManager.NameNotFoundException e) {
            return "";
        }
    }

    /** An entry tells about itself in the card when it is chosen, and does its action when it is pressed. */
    private Button addEntry(LinearLayout column, String name, String about, Runnable action) {
        Button entry = Ui.entry(this, name, () -> { });
        entry.setTag(about);
        entry.setOnClickListener(view -> {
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
        backdrop.loadArt();
        BuildService.watch(this::refresh);
        refresh();
        considerLastRun();
    }

    @Override
    protected void onPause() {
        BuildService.watch(null);
        super.onPause();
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
            state = name + " is not where it was. Put it back, or press the button and choose it again.";
        } else if (ready && BuildService.isRunning()) {
            GameBuild.Progress now = BuildService.progress();
            play.setText("BUILDING…");
            state = "The game is being built for this device" + (now == null ? "." : ", " + now.percent + " %. ") + "You can leave the app meanwhile.";
        } else if (ready && !isBuilt) {
            play.setText("BUILD THE GAME");
            state = "This version of the app has to build the game from your disc once. It takes some minutes.";
        } else if (ready) {
            play.setText("PLAY");
            state = "Ready. Playing from " + name + ".";
        } else {
            play.setText("SET UP THE GAME");
            state = "Your disc image holds the game, this app holds none of it. Four short steps, and you need the .iso file of your own disc.";
        }
        disc.setVisibility(ready ? View.VISIBLE : View.GONE);
        cheats.setVisibility(ready ? View.VISIBLE : View.GONE);
        showCheats();
        disc.setTag("The game plays from " + name + ". It is only read, so keep it where it is. Press to choose another file or to check it again.");
        status.setText(state);
    }

    private boolean hasGraphics() {
        return getPackageManager().hasSystemFeature(PackageManager.FEATURE_VULKAN_HARDWARE_VERSION, 0x401000);
    }

    private void pressPlay() {
        if (prefs.isReady() && !isDiscLost) {
            if (isBuilt && !BuildService.isRunning()) {
                startActivity(new Intent(this, GameActivity.class));
            } else {
                startActivity(new Intent(this, SetupActivity.class).putExtra(SetupActivity.BUILD, true));
            }
        } else {
            open(SetupActivity.class);
        }
    }

    /** Says so when the game went away without being asked to. */
    private void considerLastRun() {
        if (!Prefs.runMark(this).exists() || isGameRunning()) {
            return;
        }
        Prefs.runMark(this).delete();
        AlertDialog.Builder message = new AlertDialog.Builder(this, R.style.Question);
        if (!prefs.driver().isEmpty()) {
            message.setNeutralButton("Use the phone's graphics driver", (which, button) -> prefs.setDriver(Drivers.SYSTEM));
        }
        message.setTitle("The game stopped by itself")
                .setMessage("Your last save is still there. The game log says what happened, and is what to share when you report it.")
                .setPositiveButton("Open the game log", (dialog, which) -> open(LogActivity.class))
                .setNegativeButton("Close", null);
        Ui.ask(message);
    }

    private boolean isGameRunning() {
        for (ActivityManager.RunningAppProcessInfo process : getSystemService(ActivityManager.class).getRunningAppProcesses()) {
            if (process.processName.endsWith(":game")) {
                return true;
            }
        }
        return false;
    }
}
