package com.untamed.recomp;

import android.app.Activity;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** The licences of everything in the app (scripts/make-notices.py). A list of pieces, as the text is very long. */
public final class LicencesActivity extends Activity {
    private static final int LINES = 24;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        List<String> pieces = read();
        LinearLayout page = Ui.column(this);
        int side = Ui.dp(this, 32);
        page.setPadding(side, Ui.dp(this, 20), side, Ui.dp(this, 14));
        page.addView(Ui.heading(this, "Licences"));
        ListView list = new ListView(this);
        list.setBackground(Ui.card(this));
        int inside = Ui.dp(this, 10);
        list.setPadding(inside, inside, inside, inside);
        list.setDivider(null);
        list.setAdapter(new BaseAdapter() {
            @Override
            public int getCount() {
                return pieces.size();
            }

            @Override
            public Object getItem(int at) {
                return pieces.get(at);
            }

            @Override
            public long getItemId(int at) {
                return at;
            }

            @Override
            public View getView(int at, View old, ViewGroup parent) {
                TextView view = old instanceof TextView ? (TextView) old : Ui.text(LicencesActivity.this, "", 11, Ui.TEXT);
                view.setTypeface(Typeface.MONOSPACE);
                view.setText(pieces.get(at));
                return view;
            }
        });
        LinearLayout.LayoutParams rest = new LinearLayout.LayoutParams(Ui.MATCH, 0, 1);
        rest.topMargin = Ui.dp(this, 10);
        page.addView(list, rest);
        page.addView(Ui.secondary(this, "Back to the main screen", this::finish), Ui.wide(this, 10));
        Backdrop backdrop = new Backdrop(this, false);
        backdrop.addView(page, Ui.MATCH, Ui.MATCH);
        Ui.show(this, backdrop);
    }

    private List<String> read() {
        List<String> pieces = new ArrayList<>();
        try (InputStream in = getAssets().open("licences.txt")) {
            String[] lines = new String(in.readAllBytes(), StandardCharsets.UTF_8).split("\n", -1);
            for (int i = 0; i < lines.length; i += LINES) {
                pieces.add(String.join("\n", java.util.Arrays.asList(lines).subList(i, Math.min(lines.length, i + LINES))));
            }
        } catch (IOException e) {
            pieces.add("The licences are missing from this app. They are in THIRD_PARTY.md of its source.");
        }
        return pieces;
    }
}
