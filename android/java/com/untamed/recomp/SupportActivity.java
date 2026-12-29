package com.untamed.recomp;

import android.app.Activity;
import android.content.ClipData;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.io.File;
import java.io.IOException;

/** Makes the support pack, after saying what is in it. */
public final class SupportActivity extends Activity {
    private interface Use {
        void with(File pack) throws IOException;
    }

    private TextView result;
    private Button save;
    private Button share;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout page = Ui.column(this);
        int side = Ui.dp(this, 32);
        page.setPadding(side, Ui.dp(this, 20), side, Ui.dp(this, 20));
        page.addView(Ui.heading(this, "Support pack"));
        page.addView(Ui.text(this, "One zip file with what is needed to find out what went wrong. Make it soon after the problem, then attach it to your report.",
                14, Ui.TEXT), Ui.wide(this, 4));
        page.addView(Ui.label(this, "In it"), Ui.wide(this, 16));
        page.addView(Ui.text(this, "Your device, Android version, chip, memory and free space\nThe app's settings, cheats and last speed test, and how long you have played\n"
                + "The logs of the last five times you played, and of building the game\nHow the game ended, and what Android noted about it\n"
                + "The name, place and size of your disc image", 14, Ui.TEXT), Ui.wide(this, 4));
        page.addView(Ui.label(this, "Not in it"), Ui.wide(this, 14));
        page.addView(Ui.text(this, "Your disc, the built game, your save, your accounts or any other file of yours", 14, Ui.TEXT), Ui.wide(this, 4));
        LinearLayout buttons = Ui.row(this);
        save = Ui.secondary(this, "Save to Downloads", () -> make(pack -> SupportPack.keepInDownloads(this, pack),
                "Saved to Downloads as "));
        share = Ui.secondary(this, "Share", () -> make(this::share, "Made "));
        buttons.addView(save, new LinearLayout.LayoutParams(0, Ui.WRAP, 1));
        LinearLayout.LayoutParams half = new LinearLayout.LayoutParams(0, Ui.WRAP, 1);
        half.setMarginStart(Ui.dp(this, 10));
        buttons.addView(share, half);
        page.addView(buttons, Ui.wide(this, 18));
        result = Ui.text(this, "The app sends nothing by itself.", 13, Ui.QUIET);
        result.setAccessibilityLiveRegion(TextView.ACCESSIBILITY_LIVE_REGION_POLITE);
        page.addView(result, Ui.wide(this, 8));
        page.addView(Ui.secondary(this, "Back", this::finish), Ui.wide(this, 16));
        ScrollView scroll = new ScrollView(this);
        scroll.setFocusable(false);
        scroll.addView(page);
        Ui.showPage(this, scroll);
    }

    private void make(Use use, String done) {
        save.setEnabled(false);
        share.setEnabled(false);
        result.setText("Making the pack...");
        new Thread(() -> {
            String words;
            try {
                File pack = new SupportPack(getApplicationContext()).make();
                use.with(pack);
                words = done + pack.getName() + ", " + Math.max(1, pack.length() >> 10) + " KB.";
            } catch (IOException | RuntimeException e) {
                Log.w("untamed", "no support pack", e);
                words = "That did not work: " + e.getMessage();
            }
            String shown = words;
            runOnUiThread(() -> {
                result.setText(shown);
                save.setEnabled(true);
                share.setEnabled(true);
            });
        }, "support pack").start();
    }

    private void share(File pack) {
        Uri uri = SharedFiles.of(this, pack);
        Intent send = new Intent(Intent.ACTION_SEND).setType(SharedFiles.TYPE).putExtra(Intent.EXTRA_STREAM, uri)
                .putExtra(Intent.EXTRA_SUBJECT, "Untamed support pack").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        // The chooser hands the permission on only for what is in here.
        send.setClipData(ClipData.newRawUri(pack.getName(), uri));
        runOnUiThread(() -> startActivity(Intent.createChooser(send, "Share the support pack")));
    }
}
