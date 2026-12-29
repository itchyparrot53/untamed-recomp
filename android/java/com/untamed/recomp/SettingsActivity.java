package com.untamed.recomp;

import android.app.Activity;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;

/** Only settings that change something, each with one plain sentence. */
public final class SettingsActivity extends Activity {
    private Prefs prefs;
    private LinearLayout page;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = new Prefs(this);
        page = Ui.column(this);
        int side = Ui.dp(this, 32);
        page.setPadding(side, Ui.dp(this, 20), side, Ui.dp(this, 20));
        page.addView(Ui.heading(this, "Settings"));
        page.addView(Ui.text(this, "Changes count from the next start of the game. The menu in the game (Back, or Select and Start) can change many of them while you play.", 14, Ui.TEXT), Ui.wide(this, 4));

        addGroup("Picture");
        addNumbers("Most frames per second", "Fewer frames keep the device cooler and the battery longer.",
                Prefs.LIMITS, prefs::limit, prefs::setLimit);
        addNumbers("Detail", "How many times the console's pixels are drawn. 2 and 4 look much better but are slower. "
                + "The first start after a change shows a black screen for a minute or two while it prepares.", Prefs.DETAILS, prefs::detail, prefs::setDetail);
        addSwitch(Prefs.UPSCALE, "Cleaner edges on the screen", "Enlarges the picture along its edges instead of just stretching it. Costs almost nothing.");
        addSwitch(Prefs.VIVID, "Vivid colours", "A little more contrast and colour than the console had.");
        addSwitch(Prefs.SMOOTH_EDGES, "Smooth edges", "Softens jagged lines. Costs a little speed.");
        addSwitch(Prefs.SHARP, "The console's own edge smoothing", "Finer than the one above, but slow and hot on a phone.");
        addSwitch(Prefs.FRAME_RATE, "Show the frame rate", "A small number at the top of the game.");
        addSwitch(Prefs.SAVE_MEMORY, "Keep memory low",
                "Lets go of graphics the game has not used for a while. Leave it on unless you have memory to spare.");
        addSwitch(Prefs.FAST, "Fast graphics", "Leave it on. Turn it off only if something in the picture is wrong.");
        addGroup("Sound");
        addVolume();
        addGroup("Controls");
        addSwitch(Prefs.TOUCH, "On-screen controls", "Buttons on the screen, for playing without a controller. They go away while you use one. "
                + "The menu in the game can move and resize them.");
        addSwitch(Prefs.VIBRATION, "Vibration", "Rumble, on controllers that have it.");
        addGroup("Updates");
        addSwitch(Prefs.UPDATES, "Look for updates", "Once a day, the app asks GitHub for its newest version and tells you if there is a newer one. "
                + "It sends nothing about you or your device.");
        Button look = Ui.secondary(this, "Look now", () -> { });
        look.setOnClickListener(view -> {
            look.setText("Looking...");
            look.setEnabled(false);
            Updates.look(this, prefs, isFound -> {
                String newer = Updates.newer(this, prefs);
                look.setEnabled(true);
                look.setText(!isFound ? "No answer. Are you online? Press to try again" : newer == null ? "You have the newest version" : "Get version " + newer);
                if (isFound && newer != null) {
                    Updates.recommend(this, newer);
                }
            });
        });
        page.addView(look, Ui.wide(this, 8));
        page.addView(Ui.secondary(this, "Back to the main screen", this::finish), Ui.wide(this, 20));

        ScrollView scroll = new ScrollView(this);
        scroll.setFocusable(false);
        scroll.addView(page);
        Backdrop backdrop = new Backdrop(this, false);
        backdrop.addView(scroll, Ui.MATCH, Ui.MATCH);
        Ui.show(this, backdrop);
    }

    private void addGroup(String name) {
        page.addView(Ui.label(this, name), Ui.wide(this, 20));
    }

    private void addSwitch(String key, String name, String hint) {
        Switch view = Ui.toggle(this, name, prefs.isOn(key));
        view.setOnCheckedChangeListener((button, on) -> prefs.setOn(key, on));
        page.addView(view, Ui.wide(this, 4));
        page.addView(Ui.text(this, hint, 13, Ui.QUIET));
    }

    private interface Choice {
        void choose(int value);
    }

    /** A row of numbers of which one is chosen. */
    private void addNumbers(String name, String hint, int[] numbers, java.util.function.IntSupplier current, Choice choice) {
        page.addView(Ui.text(this, name, 16, Ui.WHITE), Ui.wide(this, 8));
        LinearLayout row = Ui.row(this);
        Button[] buttons = new Button[numbers.length];
        Runnable mark = () -> {
            for (int i = 0; i < buttons.length; i++) {
                boolean chosen = numbers[i] == current.getAsInt();
                buttons[i].setText((chosen ? "✓ " : "") + numbers[i]);
                Ui.choose(buttons[i], chosen);
            }
        };
        for (int i = 0; i < buttons.length; i++) {
            int number = numbers[i];
            buttons[i] = Ui.secondary(this, "", () -> {
                choice.choose(number);
                mark.run();
            });
            LinearLayout.LayoutParams part = new LinearLayout.LayoutParams(0, Ui.WRAP, 1);
            part.setMarginStart(i == 0 ? 0 : Ui.dp(this, 8));
            row.addView(buttons[i], part);
        }
        mark.run();
        page.addView(row, Ui.wide(this, 6));
        page.addView(Ui.text(this, hint, 13, Ui.QUIET), Ui.wide(this, 6));
    }

    private void addVolume() {
        TextView name = Ui.text(this, "", 16, Ui.WHITE);
        page.addView(name, Ui.wide(this, 8));
        SeekBar bar = new SeekBar(this);
        bar.setMax(20);
        bar.setKeyProgressIncrement(1);
        bar.setProgress(prefs.volume() / 5);
        bar.setProgressTintList(ColorStateList.valueOf(Ui.GOLD));
        bar.setThumbTintList(ColorStateList.valueOf(Ui.GOLD));
        bar.setContentDescription("Game volume");
        name.setText("Game volume: " + prefs.volume() + "%");
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int step, boolean fromUser) {
                prefs.setVolume(step * 5);
                name.setText("Game volume: " + step * 5 + "%");
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
            }
        });
        page.addView(bar, Ui.wide(this, 6));
    }
}
