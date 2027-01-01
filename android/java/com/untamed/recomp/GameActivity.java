package com.untamed.recomp;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.Process;
import android.os.SystemClock;
import android.system.ErrnoException;
import android.system.Os;
import android.util.Log;
import android.view.Gravity;
import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import dev.rexglue.app.ReXActivity;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/** The game, in a process of its own: ending the process is the one sure way to end the game. */
public final class GameActivity extends ReXActivity {
    private final Handler handler = new Handler(Looper.getMainLooper());
    private static final String TEST_PAD = "test-pad.txt";
    /** How long the Menu button stays after a touch, for those who play without the controls on the screen. */
    private static final int BUTTON_STAYS = 3500;
    /** A button that closes the menu is up again before the game hears of buttons. */
    private static final int LET_GO = 120;
    private static final String[] OFF_ON = {"Off", "On"};

    private Prefs prefs;
    private FrameLayout layer;
    private TextView counter;
    private TouchPad pad;
    private Button menuButton;
    /** The loading picture goes after this time whatever happens, so that it never hides a game that runs. */
    private static final int LOADING_MOST = 240000;
    private static final int PLAYED_EACH = 60000;
    private View loading;
    private boolean isLeaving;
    private long playedFrom;
    private GameMenu menu;
    private LinearLayout tools;
    /** The settings that this run was started with, of those that a running game cannot change. */
    private String startedWith;
    private boolean isPadAway;
    private boolean isSelectHeld;
    private boolean isStartHeld;

    @Override
    protected void onCreate(Bundle state) {
        prefs = new Prefs(this);
        startedWith = prefs.fixed();
        try {
            Prefs.runMark(this).createNewFile();
        } catch (IOException e) {
            Log.w("untamed", "no run mark", e);
        }
        try {
            // Read by port/src/phone_waits.cpp.
            Os.setenv("UNTAMED_MAX_FPS", String.valueOf(prefs.limit()), true);
            // Read by port/src/quality.cpp.
            Os.setenv("UNTAMED_SCENERY", String.valueOf(prefs.scenery()), true);
            Os.setenv("UNTAMED_PLACE_THREADS", prefs.isOn(Prefs.FAST) ? "1" : "0", true);
            File pad = new File(getExternalFilesDir(null), TEST_PAD);
            if (isForTests() && pad.exists()) {
                // For tests over adb (scripts/thor.py): a controller that a file moves, and lines about the menus.
                Os.setenv("UNTAMED_TEST_PAD", pad.getPath(), true);
                Os.setenv("UNTAMED_TRACE_UI", "1", true);
            }
            // Read by port/src/wide_view.cpp.
            Os.setenv("UNTAMED_SHAPE", prefs.shape(), true);
            // Read by port/src/cheats.cpp.
            Os.setenv("UNTAMED_CHEATS", Cheats.chosen(prefs), true);
            Os.setenv("UNTAMED_CHEATS_REPORT", Cheats.report(this).getPath(), true);
            Cheats.keepSave(this, prefs);
            Os.setenv("UNTAMED_REPORT", String.valueOf(Prefs.REPORT_SECONDS), true);
        } catch (ErrnoException e) {
            Log.w("untamed", "no frame limit", e);
        }
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().setDecorFitsSystemWindows(false);
        watchBars();
        createLayer();
        started = System.currentTimeMillis();
        told.addAll(Cheats.reported(this));
        told.remove(Cheats.MONEY.name());
        handler.postDelayed(listening, 1000);
    }

    // Time of play

    /** Counts while the game is in front, and once a minute, so that a crash loses little. */
    @Override
    protected void onResume() {
        super.onResume();
        playedFrom = SystemClock.elapsedRealtime();
        note(false);
        handler.postDelayed(playing, PLAYED_EACH);
    }

    @Override
    protected void onPause() {
        handler.removeCallbacks(playing);
        note(isLeaving);
        super.onPause();
    }

    private void note(boolean ended) {
        long now = SystemClock.elapsedRealtime();
        long seconds = (now - playedFrom) / 1000;
        // What is left of a second counts the next time.
        playedFrom += seconds * 1000;
        Prefs.played(this).add(seconds, System.currentTimeMillis(), ended);
    }

    private final Runnable playing = this::playOn;

    private void playOn() {
        note(false);
        handler.postDelayed(playing, PLAYED_EACH);
    }

    // What the game says about the cheats

    private long started;
    private final java.util.Set<String> told = new java.util.HashSet<>();

    /** Reads the game's report each second until all that the player chose has arrived, and says so. */
    private final Runnable listening = new Runnable() {
        @Override
        public void run() {
            boolean isWaiting = false;
            List<Cheats> arrived = new ArrayList<>();
            List<String> reported = Cheats.report(GameActivity.this).lastModified() >= started ? Cheats.reported(GameActivity.this) : new ArrayList<>();
            for (Cheats cheat : Cheats.values()) {
                if (cheat.isChosen(prefs) && !told.contains(cheat.name())) {
                    if (reported.contains(cheat.name())) {
                        told.add(cheat.name());
                        arrived.add(cheat);
                    } else {
                        isWaiting = true;
                    }
                }
            }
            if (!arrived.isEmpty()) {
                say(Cheats.arrived(arrived));
            }
            if (isWaiting) {
                handler.postDelayed(this, 1000);
            }
        }
    };

    /** Words at the top of the game for some seconds. Android's own message would cut them after two lines. */
    private void say(String words) {
        TextView banner = Ui.text(this, words, 14, Ui.WHITE);
        banner.setBackgroundColor(0xD0101112);
        int inside = Ui.dp(this, 12);
        banner.setPadding(inside, inside / 2, inside, inside / 2);
        banner.setMaxWidth(Ui.dp(this, 420));
        FrameLayout.LayoutParams place = new FrameLayout.LayoutParams(Ui.WRAP, Ui.WRAP, Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        place.topMargin = Ui.dp(this, 52);
        layer.addView(banner, place);
        handler.postDelayed(() -> layer.removeView(banner), 8000);
    }

    // What lies over the game

    private void createLayer() {
        layer = new FrameLayout(this);
        // Nothing under a camera hole.
        layer.setOnApplyWindowInsetsListener((view, insets) -> {
            android.graphics.Insets cut = insets.getInsets(WindowInsets.Type.displayCutout());
            view.setPadding(cut.left, cut.top, cut.right, cut.bottom);
            return insets;
        });
        pad = new TouchPad(this, this::sendTouch);
        pad.setBelow(mSurface);
        pad.setLayout(prefs.touchLayout());
        layer.addView(pad, Ui.MATCH, Ui.MATCH);

        counter = Ui.text(this, "", 14, Ui.WHITE);
        counter.setTypeface(Ui.wordsBold(this));
        counter.setBackgroundColor(0x90000000);
        int inside = Ui.dp(this, 6);
        counter.setPadding(inside, inside / 3, inside, inside / 3);
        layer.addView(counter, new FrameLayout.LayoutParams(Ui.WRAP, Ui.WRAP, Gravity.TOP | Gravity.CENTER_HORIZONTAL));

        menuButton = Ui.secondary(this, "MENU", this::openMenu);
        menuButton.setTextSize(13);
        menuButton.setMinHeight(Ui.dp(this, 36));
        menuButton.setAlpha(0.8f);
        // Never the first thing that a controller's cross finds.
        menuButton.setFocusable(false);
        int side = Ui.dp(this, 14);
        menuButton.setPadding(side, 0, side, 0);
        menuButton.setMinimumWidth(0);
        menuButton.setMinWidth(0);
        FrameLayout.LayoutParams corner = new FrameLayout.LayoutParams(Ui.WRAP, Ui.WRAP, Gravity.TOP | Gravity.START);
        corner.setMargins(side, Ui.dp(this, 10), 0, 0);
        layer.addView(menuButton, corner);

        createLoading();
        menu = new GameMenu(this, this::onMenuClosed);
        layer.addView(menu, Ui.MATCH, Ui.MATCH);
        addContentView(layer, new ViewGroup.LayoutParams(Ui.MATCH, Ui.MATCH));
        showPad();
        showCounter();
    }

    /** A picture until the game draws its first one, which takes a while the first time. */
    private void createLoading() {
        Backdrop picture = new Backdrop(this, false);
        picture.showLoading(true);
        LinearLayout words = Ui.column(this);
        int side = Ui.dp(this, 32);
        words.setPadding(side, 0, side, Ui.dp(this, 28));
        words.setGravity(Gravity.BOTTOM);
        words.addView(Ui.label(this, "Loading"));
        words.addView(Ui.heading(this, "Starting the game"), Ui.wide(this, 2));
        String[] tips = {
            "The first start gets the graphics ready, which can take a minute or two. It's quicker after that.",
            "Press Back, or Select and Start together, to open this app's menu while you play.",
            "You can change the picture, speed and controls from that menu without leaving the game.",
            "Back up your progress now and then, under Saves on the app's main screen."};
        TextView tip = Ui.text(this, tips[prefs.mayTell("firstLoading", 2) ? 0 : new java.util.Random().nextInt(tips.length)], 15, Ui.TEXT);
        tip.setMaxWidth(getResources().getDisplayMetrics().widthPixels * 43 / 100);
        words.addView(tip, new LinearLayout.LayoutParams(Ui.WRAP, Ui.WRAP));
        picture.addView(words, Ui.MATCH, Ui.MATCH);
        // Nothing below it gets a touch.
        picture.setClickable(true);
        layer.addView(picture, Ui.MATCH, Ui.MATCH);
        loading = picture;
        handler.postDelayed(waiting, 250);
        handler.postDelayed(this::endLoading, LOADING_MOST);
    }

    private final Runnable waiting = this::waitForGame;

    private void waitForGame() {
        float rate = 0;
        try {
            rate = frameRate();
        } catch (UnsatisfiedLinkError e) {
            Log.i("untamed", "the game library is not loaded yet");
        }
        if (rate > 0) {
            endLoading();
        } else if (loading != null) {
            handler.postDelayed(waiting, 250);
        }
    }

    private void endLoading() {
        View picture = loading;
        loading = null;
        if (picture != null) {
            picture.setClickable(false);
            picture.animate().alpha(0).setDuration(400).withEndAction(() -> layer.removeView(picture));
            // With the controls on the screen there is a Menu button to see.
            if (!prefs.isOn(Prefs.TOUCH) && prefs.mayTell("menu", 3)) {
                Toast.makeText(this, "To open the menu, press Back, or Select and Start together, or touch the screen", Toast.LENGTH_LONG).show();
            }
        }
    }

    private void showPad() {
        boolean isUsed = prefs.isOn(Prefs.TOUCH) && !isPadAway && !menu.isOpen();
        if (!isUsed) {
            pad.releaseAll();
        }
        pad.setVisibility(isUsed ? View.VISIBLE : View.GONE);
        menuButton.setVisibility(isUsed ? View.VISIBLE : View.GONE);
    }

    private void showCounter() {
        handler.removeCallbacks(counting);
        boolean isOn = prefs.isOn(Prefs.FRAME_RATE);
        counter.setVisibility(isOn ? View.VISIBLE : View.GONE);
        if (isOn) {
            counting.run();
        }
    }

    private void sendTouch(int buttons, int left, int right, int leftX, int leftY, int rightX, int rightY) {
        ask(() -> touch(buttons, left, right, leftX, leftY, rightX, rightY));
    }

    /** The game's library is there a moment after this screen. */
    private static void ask(Runnable what) {
        try {
            what.run();
        } catch (UnsatisfiedLinkError e) {
            Log.w("untamed", "the game library is not loaded", e);
        }
    }

    private static native void touch(int buttons, int left, int right, int leftX, int leftY, int rightX, int rightY);

    /** The game pauses and gets no input while the menu is open. */
    private static native void menu(boolean isOpen);

    /** Whether the game has a track loaded to ride on. */
    private static native boolean onTrack();

    /** Changes a setting of the running game. */
    private static native boolean change(String name, String value);

    /** A touch brings the controls back, or the Menu button for a while. A controller sends the controls away. */
    @Override
    public boolean dispatchTouchEvent(MotionEvent event) {
        boolean isDone = event.getActionMasked() == MotionEvent.ACTION_UP;
        boolean result = super.dispatchTouchEvent(event);
        if (isDone && !menu.isOpen() && tools == null) {
            if (prefs.isOn(Prefs.TOUCH)) {
                if (isPadAway) {
                    isPadAway = false;
                    showPad();
                }
            } else {
                menuButton.setVisibility(View.VISIBLE);
                handler.removeCallbacks(hideButton);
                handler.postDelayed(hideButton, BUTTON_STAYS);
            }
        }
        return result;
    }

    private final Runnable hideButton = () -> {
        if (!prefs.isOn(Prefs.TOUCH)) {
            menuButton.setVisibility(View.GONE);
        }
    };

    private void hearController() {
        if (!isPadAway && !menu.isOpen() && tools == null && prefs.isOn(Prefs.TOUCH)) {
            isPadAway = true;
            showPad();
        }
    }

    // The menu

    private void openMenu() {
        if (menu.isOpen() || tools != null) {
            return;
        }
        // The launcher may have changed something while the game was in the background.
        prefs = new Prefs(this);
        handler.removeCallbacks(letGame);
        endTest();
        pad.releaseAll();
        ask(() -> menu(true));
        menu.open(new GameMenu.Page("Menu", this::createMenu));
        showPad();
    }

    private void onMenuClosed() {
        if (tools == null) {
            showPad();
            handler.postDelayed(letGame, LET_GO);
        }
    }

    private final Runnable letGame = () -> ask(() -> menu(false));

    private List<GameMenu.Row> createMenu() {
        List<GameMenu.Row> rows = new ArrayList<>();
        rows.add(GameMenu.Row.press("Resume", "Carry on playing.", menu::close));
        rows.add(createQuality());
        rows.add(GameMenu.Row.press("Speed test", "Measures how fast this device runs the game on a track, then suggests a quality.",
                () -> menu.push(new GameMenu.Page("Speed test", this::createTest))));
        rows.add(GameMenu.Row.press("Picture", "Speed, detail, colours and the graphics driver.",
                () -> menu.push(new GameMenu.Page("Picture", this::createPicture))));
        rows.add(GameMenu.Row.press("Sound and controls", "Volume, vibration and on-screen controls.",
                () -> menu.push(new GameMenu.Page("Sound and controls", this::createControls))));
        rows.add(GameMenu.Row.press("Cheats", "Free gear and money.", () -> menu.push(new GameMenu.Page("Cheats", this::createCheats))));
        addRestart(rows);
        rows.add(GameMenu.Row.press("Exit the game", "Return to the app's main screen.",
                () -> menu.push(new GameMenu.Page("Exit the game?", this::createExit))));
        return rows;
    }

    private GameMenu.Row createQuality() {
        Quality[] all = Quality.values();
        Quality now = Quality.current(prefs);
        // The player's own mix is there only while it is what counts.
        String[] names = new String[all.length + (now == null ? 1 : 0)];
        for (int i = 0; i < all.length; i++) {
            names[i] = all[i].title;
        }
        if (now == null) {
            names[all.length] = Quality.name(prefs);
        }
        String about = now == null ? "Your own mix of settings. Press to choose a preset." : now.about;
        return GameMenu.Row.values("Quality", about + (isWaiting() ? " Restart the game to see the full change." : ""), names,
                () -> Quality.current(prefs) == null ? all.length : Quality.current(prefs).ordinal(), at -> {
                    if (at < all.length) {
                        use(all[at]);
                    }
                });
    }

    private void use(Quality quality) {
        quality.choose(prefs);
        applyLive();
        ask(() -> change("scenery", String.valueOf(prefs.scenery())));
    }

    private boolean isWaiting() {
        return !prefs.fixed().equals(startedWith);
    }

    // The speed test

    private static final int TEST_SECONDS = 25;
    /** The first moments after the menu are not counted. */
    private static final int TEST_WARM_UP = 3;
    private final List<Float> rates = new ArrayList<>();
    private TextView testing;
    private Quality tested;

    private List<GameMenu.Row> createTest() {
        List<GameMenu.Row> rows = new ArrayList<>();
        Quality now = Quality.current(prefs);
        String ride = "Ride as you normally would for " + TEST_SECONDS + " seconds. A track you've ridden before, with other riders, works best.";
        if (now == null) {
            rows.add(GameMenu.Row.press("Use Medium first", "The test needs one of the presets, and you're using your own mix.", () -> {
                use(Quality.MEDIUM);
                menu.back();
            }));
        } else if (isWaiting()) {
            addRestart(rows);
        } else if (!onTrack()) {
            rows.add(GameMenu.Row.press("Back to the game", "The test needs a track. Start any event or free ride, then open this menu again.", menu::close));
        } else {
            rows.add(GameMenu.Row.press("Start", ride, () -> startTest(now)));
        }
        Quality.Speed speed = prefs.speed();
        if (speed != null) {
            rows.add(GameMenu.Row.press("Last result", describe(speed), () -> menu.push(new GameMenu.Page("Speed test", () -> createResult(speed)))));
        }
        return rows;
    }

    private void startTest(Quality now) {
        tested = now;
        rates.clear();
        menu.close();
        ask(() -> change("max_fps", "0"));
        testing = Ui.text(this, "", 15, Ui.WHITE);
        testing.setBackgroundColor(0xD0101112);
        int inside = Ui.dp(this, 12);
        testing.setPadding(inside, inside / 2, inside, inside / 2);
        FrameLayout.LayoutParams place = new FrameLayout.LayoutParams(Ui.WRAP, Ui.WRAP, Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        place.topMargin = Ui.dp(this, 34);
        layer.addView(testing, place);
        testStep = -2 * TEST_WARM_UP;
        step.run();
    }

    private int testStep;

    private final Runnable step = this::testOn;

    /** Twice a second. */
    private void testOn() {
        if (testStep >= 0) {
            ask(() -> rates.add(frameRate()));
        }
        if (++testStep > 2 * TEST_SECONDS) {
            endTest();
            finishTest();
            return;
        }
        testing.setText("Speed test: keep riding, " + (TEST_SECONDS - Math.max(0, testStep) / 2) + " s left");
        handler.postDelayed(step, 500);
    }

    /** Also when the player opens the menu before the time is over. */
    private void endTest() {
        handler.removeCallbacks(step);
        if (testing != null) {
            layer.removeView(testing);
            testing = null;
            ask(() -> change("max_fps", String.valueOf(prefs.limit())));
        }
    }

    private void finishTest() {
        float sum = 0;
        float slowest = Float.MAX_VALUE;
        for (float rate : rates) {
            sum += rate;
            slowest = Math.min(slowest, rate);
        }
        if (sum <= 0) {
            say("The speed test couldn't measure anything. Try again on a track.");
            return;
        }
        Quality.Speed speed = new Quality.Speed(tested, sum / rates.size(), slowest);
        prefs.setSpeed(speed);
        openMenu();
        menu.push(new GameMenu.Page("Speed test", () -> createResult(speed)));
    }

    private static String describe(Quality.Speed speed) {
        return String.format(Locale.ROOT, "%s averaged %.0f frames per second, and %.0f at its slowest.", speed.tested.title, speed.average, speed.slowest);
    }

    private List<GameMenu.Row> createResult(Quality.Speed speed) {
        List<GameMenu.Row> rows = new ArrayList<>();
        Quality fast = speed.forSpeed();
        Quality fine = speed.forLooks();
        rows.add(createAdvice(speed, fine, fast == fine ? "Best for this device" : "Best looks"));
        if (fast != fine) {
            rows.add(createAdvice(speed, fast, "Best speed"));
        }
        rows.add(GameMenu.Row.press("Keep " + Quality.name(prefs), describe(speed), menu::close));
        addRestart(rows);
        return rows;
    }

    private GameMenu.Row createAdvice(Quality.Speed speed, Quality quality, String why) {
        String expected = quality == speed.tested ? describe(speed)
                : String.format(Locale.ROOT, "%s Expect about %.0f with this one.", describe(speed), speed.of(quality));
        return GameMenu.Row.press(why + ": " + quality.title, expected, () -> {
            use(quality);
            menu.push(new GameMenu.Page(quality.title, () -> {
                List<GameMenu.Row> rows = new ArrayList<>();
                addRestart(rows);
                rows.add(GameMenu.Row.press("Resume", isWaiting() ? "The new detail needs a restart."
                        : "It's on now. Trees and grass change on the next track.", menu::close));
                return rows;
            }));
        });
    }

    private List<GameMenu.Row> createPicture() {
        List<GameMenu.Row> rows = new ArrayList<>();
        String now = " Takes effect straight away.";
        String later = " Takes effect when you restart the game.";
        rows.add(numbers("Frame rate limit", "A lower limit keeps the device cooler and makes the battery last longer." + now,
                Prefs.LIMITS, prefs::limit, value -> {
                    prefs.setLimit(value);
                    ask(() -> change("max_fps", String.valueOf(value)));
                }));
        rows.add(live(Prefs.UPSCALE, "Cleaner edges", "Sharpens edges as the picture is enlarged, instead of just stretching it." + now));
        rows.add(live(Prefs.VIVID, "Vivid colours", "A little more contrast and colour than on the console." + now));
        rows.add(toggle(Prefs.FRAME_RATE, "Show frame rate", "A small counter at the top of the screen." + now, this::showCounter));
        rows.add(numbers("Detail", "Draws 1, 2 or 4 times as many pixels as the console. 2 and 4 look much better but run slower." + later,
                Prefs.DETAILS, prefs::detail, prefs::setDetail));
        rows.add(numbers("Trees and grass", "How far into the distance they're drawn, as a percentage. Lower is faster. Takes effect on the next "
                + "track.",
                SettingsActivity.SCENERY, prefs::scenery, value -> {
                    prefs.setScenery(value);
                    ask(() -> change("scenery", String.valueOf(value)));
                }));
        rows.add(toggle(Prefs.WIDE, "Widescreen", prefs.wideHint() + later, () -> { }));
        rows.add(toggle(Prefs.SMOOTH_EDGES, "Smooth edges", "Softens jagged lines. Runs slightly slower." + later, () -> { }));
        List<Drivers.Driver> drivers = Drivers.installed(this);
        if (!drivers.isEmpty()) {
            List<String> ids = new ArrayList<>(Arrays.asList(Drivers.SYSTEM));
            List<String> names = new ArrayList<>(Arrays.asList("Built-in"));
            for (Drivers.Driver driver : drivers) {
                ids.add(driver.id);
                names.add(driver.name);
            }
            rows.add(GameMenu.Row.values("Graphics driver", "The software that runs the graphics chip. You can add others under Settings in the "
                    + "app." + later,
                    names.toArray(new String[0]), () -> Math.max(0, ids.indexOf(prefs.driver())), at -> prefs.setDriver(ids.get(at))));
        }
        addRestart(rows);
        return rows;
    }

    private List<GameMenu.Row> createControls() {
        List<GameMenu.Row> rows = new ArrayList<>();
        String[] steps = new String[11];
        for (int i = 0; i < steps.length; i++) {
            steps[i] = i * 10 + "%";
        }
        rows.add(GameMenu.Row.values("Game volume", "Takes effect straight away.", steps, () -> Math.round(prefs.volume() / 10f), at -> {
            prefs.setVolume(at * 10);
            applyLive();
        }));
        rows.add(live(Prefs.VIBRATION, "Vibration", "Rumble, if your controller has it."));
        rows.add(toggle(Prefs.TOUCH, "On-screen controls", "Buttons on the screen, so you can play without a controller. They hide while you're "
                + "using one.",
                () -> isPadAway = false));
        if (prefs.isOn(Prefs.TOUCH)) {
            rows.add(GameMenu.Row.press("Arrange controls", "Move, resize or hide them.", this::arrange));
        }
        return rows;
    }

    private List<GameMenu.Row> createCheats() {
        List<GameMenu.Row> rows = new ArrayList<>();
        for (Cheats cheat : Cheats.values()) {
            boolean isOwned = cheat.isOwned(this);
            rows.add(GameMenu.Row.values(cheat.title, cheat.about(this, prefs), isOwned ? new String[] {"Unlocked"} : OFF_ON,
                    () -> !isOwned && cheat.isChosen(prefs) ? 1 : 0, at -> {
                        if (!isOwned) {
                            cheat.choose(prefs, at == 1);
                            Cheats.keepSave(this, prefs);
                            ask(() -> change("cheats", Cheats.chosen(prefs)));
                            handler.removeCallbacks(listening);
                            handler.postDelayed(listening, 1000);
                        }
                    }));
        }
        return rows;
    }

    private List<GameMenu.Row> createExit() {
        String about = "You'll lose any race in progress, but everything already saved is safe.";
        List<GameMenu.Row> rows = new ArrayList<>();
        rows.add(GameMenu.Row.press("Keep playing", about, menu::close));
        rows.add(GameMenu.Row.press("Exit", about, this::leave));
        return rows;
    }

    private void addRestart(List<GameMenu.Row> rows) {
        if (isWaiting()) {
            rows.add(GameMenu.Row.press("Restart the game", "Applies the changes that need a restart. You'll lose any race in progress, but "
                    + "everything already saved is safe.", () -> {
                try {
                    Prefs.restartMark(this).createNewFile();
                } catch (IOException e) {
                    Log.w("untamed", "no restart mark", e);
                }
                leave();
            }));
        }
    }

    private void leave() {
        Prefs.runMark(this).delete();
        isLeaving = true;
        finish();
    }

    private GameMenu.Row toggle(String key, String name, String about, Runnable then) {
        return GameMenu.Row.values(name, about, OFF_ON, () -> prefs.isOn(key) ? 1 : 0, at -> {
            prefs.setOn(key, at == 1);
            then.run();
        });
    }

    private GameMenu.Row live(String key, String name, String about) {
        return toggle(key, name, about, this::applyLive);
    }

    private void applyLive() {
        for (String[] setting : prefs.live()) {
            ask(() -> change(setting[0], setting[1]));
        }
    }

    private static GameMenu.Row numbers(String name, String about, int[] numbers, java.util.function.IntSupplier current,
            java.util.function.IntConsumer choose) {
        String[] values = new String[numbers.length];
        for (int i = 0; i < values.length; i++) {
            values[i] = String.valueOf(numbers[i]);
        }
        return GameMenu.Row.values(name, about, values, () -> {
            int at = Arrays.binarySearch(numbers, current.getAsInt());
            return Math.max(0, at);
        }, at -> choose.accept(numbers[at]));
    }

    // Arranging the controls

    private void arrange() {
        tools = Ui.row(this);
        int gap = Ui.dp(this, 6);
        tools.setPadding(gap, gap, gap, gap);
        tools.setBackground(Ui.card(this));
        menu.close();
        pad.setVisibility(View.VISIBLE);
        TextView what = Ui.text(this, "", 13, Ui.TEXT);
        what.setMinWidth(Ui.dp(this, 90));
        what.setPadding(gap, 0, gap, 0);
        tools.addView(what);
        Button smaller = addTool("−", () -> pad.resizeChosen(-6));
        Button larger = addTool("+", () -> pad.resizeChosen(6));
        Button hide = addTool("Hide", pad::toggleChosen);
        addTool("Reset all", pad::sendAllHome);
        addTool("Done", this::endArranging);
        pad.setEditing(true, () -> {
            TouchPad.Control chosen = pad.chosen();
            what.setText(chosen == null ? "Drag a control" : chosen.does.isEmpty() ? "Direction buttons" : chosen.name + " " + chosen.does);
            hide.setText(chosen != null && !chosen.isShown ? "Show" : "Hide");
            for (Button button : new Button[] {smaller, larger, hide}) {
                button.setEnabled(chosen != null);
                button.setAlpha(chosen != null ? 1 : 0.4f);
            }
        });
        FrameLayout.LayoutParams place = new FrameLayout.LayoutParams(Ui.WRAP, Ui.WRAP, Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        place.topMargin = Ui.dp(this, 56);
        layer.addView(tools, place);
    }

    private Button addTool(String name, Runnable action) {
        Button button = Ui.secondary(this, name, action);
        button.setTextSize(14);
        button.setMinHeight(Ui.dp(this, 42));
        button.setMinWidth(Ui.dp(this, 48));
        button.setMinimumWidth(0);
        LinearLayout.LayoutParams place = new LinearLayout.LayoutParams(Ui.WRAP, Ui.WRAP);
        place.setMarginStart(Ui.dp(this, 5));
        tools.addView(button, place);
        return button;
    }

    private void endArranging() {
        layer.removeView(tools);
        tools = null;
        pad.setEditing(false, null);
        prefs.setTouchLayout(pad.layout());
        showPad();
        handler.postDelayed(letGame, LET_GO);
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
        handler.postDelayed(counting, 500);
    }

    private final Runnable counting = this::count;

    /** Frames per second over the last second, 0 until the game draws. */
    private static native float frameRate();

    /** The game's window takes every key, so Back is caught before it. */
    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        // A controller's B that nobody handled arrives as a Back of this kind, and is no wish to leave.
        if (event.getKeyCode() == KeyEvent.KEYCODE_BACK && (event.getFlags() & KeyEvent.FLAG_FALLBACK) == 0) {
            if (event.getAction() == KeyEvent.ACTION_UP && !event.isCanceled()) {
                onBackPressed();
            }
            return true;
        }
        boolean isDown = event.getAction() == KeyEvent.ACTION_DOWN;
        boolean isController = event.isFromSource(InputDevice.SOURCE_GAMEPAD) || KeyEvent.isGamepadButton(event.getKeyCode());
        if (isController) {
            hearController();
        }
        if (event.getKeyCode() == KeyEvent.KEYCODE_BUTTON_SELECT) {
            isSelectHeld = isDown;
        } else if (event.getKeyCode() == KeyEvent.KEYCODE_BUTTON_START) {
            isStartHeld = isDown;
        }
        if (menu.isOpen() || tools != null) {
            // The engine still learns what is held, and keeps it from the game (port/src/app_layer.cpp).
            if (isController) {
                handleKeyEvent(mSurface, event.getKeyCode(), event, null);
            }
            if (menu.isOpen()) {
                menu.onKey(event);
                return isMenuKey(event.getKeyCode()) || super.dispatchKeyEvent(event);
            }
            return isController || super.dispatchKeyEvent(event);
        }
        boolean result = super.dispatchKeyEvent(event);
        if (isDown && isSelectHeld && isStartHeld) {
            openMenu();
        }
        return result;
    }

    private static boolean isMenuKey(int key) {
        return KeyEvent.isGamepadButton(key) || key >= KeyEvent.KEYCODE_DPAD_UP && key <= KeyEvent.KEYCODE_DPAD_CENTER
                || key == KeyEvent.KEYCODE_ENTER || key == KeyEvent.KEYCODE_ESCAPE;
    }

    @Override
    public boolean dispatchGenericMotionEvent(MotionEvent event) {
        if (!event.isFromSource(InputDevice.SOURCE_JOYSTICK)) {
            return super.dispatchGenericMotionEvent(event);
        }
        if (menu.isOpen()) {
            menu.onStick(event);
        } else if (isPushed(event)) {
            hearController();
        }
        // Straight to the engine, whatever has the focus.
        return mSurface.dispatchGenericMotionEvent(event);
    }

    /** Whether a stick or trigger is truly used. Sticks at rest move a little by themselves. */
    private static boolean isPushed(MotionEvent event) {
        int[] axes = {MotionEvent.AXIS_X, MotionEvent.AXIS_Y, MotionEvent.AXIS_HAT_X, MotionEvent.AXIS_HAT_Y, MotionEvent.AXIS_GAS,
            MotionEvent.AXIS_BRAKE, MotionEvent.AXIS_RTRIGGER, MotionEvent.AXIS_LTRIGGER};
        for (int axis : axes) {
            if (Math.abs(event.getAxisValue(axis)) > 0.4f) {
                return true;
            }
        }
        return false;
    }

    @Override
    public void onBackPressed() {
        if (tools != null) {
            endArranging();
        } else if (menu.isOpen()) {
            menu.back();
        } else {
            openMenu();
        }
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
                if (word.startsWith("UNTAMED_")) {
                    try {
                        Os.setenv(word.substring(0, word.indexOf('=')), word.substring(word.indexOf('=') + 1), true);
                    } catch (ErrnoException | RuntimeException e) {
                        Log.w("untamed", "not a variable: " + word, e);
                    }
                } else if (!word.isEmpty()) {
                    list.add(word);
                }
            }
        }
        return list.toArray(new String[0]);
    }
}
