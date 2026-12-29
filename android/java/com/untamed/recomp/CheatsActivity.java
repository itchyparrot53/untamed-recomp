package com.untamed.recomp;

import android.app.Activity;
import android.os.Bundle;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;

/** The cheats as switches, each with what it gives and where to find that in the game. */
public final class CheatsActivity extends Activity {
    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        Prefs prefs = new Prefs(this);
        LinearLayout page = Ui.column(this);
        int side = Ui.dp(this, 32);
        page.setPadding(side, Ui.dp(this, 20), side, Ui.dp(this, 20));
        page.addView(Ui.heading(this, "Cheats"));
        page.addView(Ui.text(this, "The game gives you these when you open Single Player, and says so on the screen. A new player gets them once the game has saved "
                + "for the first time. The app copies your save before it changes.\n" + Cheats.CUSTOMIZE, 14, Ui.TEXT), Ui.wide(this, 4));
        for (Cheats cheat : Cheats.values()) {
            boolean isOwned = cheat.isOwned(this);
            TextView about = Ui.text(this, cheat.about(this, prefs), 13, Ui.QUIET);
            Switch view = Ui.toggle(this, isOwned ? cheat.title + " (unlocked)" : cheat.title, isOwned || cheat.isChosen(prefs));
            view.setEnabled(!isOwned);
            view.setOnCheckedChangeListener((button, on) -> {
                cheat.choose(prefs, on);
                about.setText(cheat.about(this, prefs));
            });
            page.addView(view, Ui.wide(this, 8));
            page.addView(about);
        }
        page.addView(Ui.secondary(this, "Back to the main screen", this::finish), Ui.wide(this, 20));
        ScrollView scroll = new ScrollView(this);
        scroll.setFocusable(false);
        scroll.addView(page);
        Backdrop backdrop = new Backdrop(this, false);
        backdrop.addView(scroll, Ui.MATCH, Ui.MATCH);
        Ui.show(this, backdrop);
    }
}
