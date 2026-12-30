package com.untamed.recomp;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Bundle;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;

/** The end of the last run's log, a way to share it, and the way to the support pack. */
public final class LogActivity extends Activity {
    /** What fits well into a message to another app. */
    private static final int SHOWN = 60000;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout page = Ui.column(this);
        int side = Ui.dp(this, 32);
        page.setPadding(side, Ui.dp(this, 20), side, Ui.dp(this, 14));
        page.addView(Ui.heading(this, "Game logs"));
        String text = read(Prefs.lastLog(this));
        page.addView(Ui.text(this, text == null ? "There's no log yet. The app writes one each time you play."
                : "This is the end of the log from the last time you played. It includes the name of your disc image, so check it before you share "
                        + "it. To report a problem, send a support pack instead. It has this log and everything else in one zip.", 14, Ui.TEXT), Ui.wide(this, 4));
        ScrollView scroll = new ScrollView(this);
        if (text != null) {
            TextView log = Ui.text(this, text, 10, Ui.TEXT);
            log.setTypeface(Typeface.MONOSPACE);
            log.setTextIsSelectable(true);
            int inside = Ui.dp(this, 10);
            scroll.setPadding(inside, inside, inside, inside);
            scroll.setBackground(Ui.card(this));
            scroll.addView(log);
            scroll.post(() -> scroll.fullScroll(ScrollView.FOCUS_DOWN));
        }
        LinearLayout.LayoutParams rest = new LinearLayout.LayoutParams(Ui.MATCH, 0, 1);
        rest.topMargin = Ui.dp(this, 10);
        page.addView(scroll, rest);
        LinearLayout buttons = Ui.row(this);
        byte[] report = Prefs.readAll(GameBuild.reportFile(this));
        addButton(buttons, "Support pack", () -> startActivity(new Intent(this, SupportActivity.class)));
        if (text != null) {
            addButton(buttons, "Share this log", () -> share(report == null ? text : new String(report, StandardCharsets.UTF_8) + "\n" + text));
        }
        addButton(buttons, "Back", this::finish);
        page.addView(buttons, Ui.wide(this, 10));
        Ui.showPage(this, page);
    }

    private void addButton(LinearLayout row, String name, Runnable action) {
        LinearLayout.LayoutParams part = new LinearLayout.LayoutParams(0, Ui.WRAP, 1);
        part.setMarginStart(row.getChildCount() == 0 ? 0 : Ui.dp(this, 10));
        row.addView(Ui.secondary(this, name, action), part);
    }

    private static String read(File file) {
        if (file == null) {
            return null;
        }
        try (RandomAccessFile open = new RandomAccessFile(file, "r")) {
            byte[] end = new byte[(int) Math.min(SHOWN, open.length())];
            open.seek(open.length() - end.length);
            open.readFully(end);
            return end.length == 0 ? null : new String(end, StandardCharsets.UTF_8);
        } catch (IOException e) {
            return null;
        }
    }

    private void share(String text) {
        String device = Build.MANUFACTURER + " " + Build.MODEL + ", Android " + Build.VERSION.RELEASE + "\n\n";
        Intent send = new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_SUBJECT, "Untamed game log")
                .putExtra(Intent.EXTRA_TEXT, device + text);
        startActivity(Intent.createChooser(send, "Share the game log"));
    }
}
