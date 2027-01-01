package com.untamed.recomp;

import android.app.Activity;
import android.graphics.BitmapFactory;
import android.os.Bundle;
import android.widget.FrameLayout;
import android.widget.ImageView;
import java.util.ArrayList;
import java.util.List;

/** For looking at what lies over the game, with a picture in the game's place. Only in the build for the virtual device (build-apk.ps1 -Screens). */
public final class ScreensActivity extends Activity {
    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        String open = getIntent().getStringExtra("open");
        if (open != null) {
            // Any screen of the app, straight away, for RECOMPS/tools/tour.py.
            startActivity(new android.content.Intent().setClassName(this, getPackageName() + "." + open).putExtras(getIntent()));
            finish();
            return;
        }
        if (getIntent().getBooleanExtra("starts", false)) {
            // What the game would be started with, as seen by a page and by the app as a whole, for scripts/wide-look.py.
            for (android.content.Context one : new android.content.Context[] {this, getApplicationContext()}) {
                Prefs prefs = new Prefs(one);
                android.util.Log.i("starts", "UNTAMED_SHAPE=" + prefs.shape() + " " + String.join(" ", prefs.arguments()));
            }
        }
        if (getIntent().getBooleanExtra("log", false)) {
            // A log to look at, as only the app may write in its own folder.
            java.io.File file = new java.io.File(getExternalFilesDir(null), "untamed/logs/look.log");
            file.getParentFile().mkdirs();
            StringBuilder text = new StringBuilder();
            for (int i = 0; i < 80; i++) {
                text.append(String.format(java.util.Locale.ROOT, "[21:14:%02d.120] [info] [gpu] frame %d: 16.6 ms, 214 passes, 1893 draws%n", i % 60, i * 600));
            }
            try {
                java.nio.file.Files.write(file.toPath(), text.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
            } catch (java.io.IOException e) {
                throw new java.io.UncheckedIOException(e);
            }
            startActivity(new android.content.Intent(this, LogActivity.class));
            finish();
            return;
        }
        FrameLayout layer = new FrameLayout(this);
        ImageView game = new ImageView(this);
        game.setScaleType(ImageView.ScaleType.FIT_XY);
        game.setImageBitmap(BitmapFactory.decodeFile("/sdcard/Download/game.jpg"));
        layer.addView(game, Ui.MATCH, Ui.MATCH);
        if (getIntent().getBooleanExtra("menu", false)) {
            GameMenu menu = new GameMenu(this, () -> { });
            layer.addView(menu, Ui.MATCH, Ui.MATCH);
            menu.open(getIntent().getBooleanExtra("speed", false) ? new GameMenu.Page("Speed test", this::result) : new GameMenu.Page("Menu", this::rows));
        } else {
            TouchPad pad = new TouchPad(this, (buttons, left, right, leftX, leftY, rightX, rightY) -> { });
            layer.addView(pad, Ui.MATCH, Ui.MATCH);
        }
        Ui.show(this, layer);
    }

    /** The result of a speed test, for the website's picture. */
    private List<GameMenu.Row> result() {
        String ran = "Medium averaged 44 frames per second, and 36 at its slowest.";
        List<GameMenu.Row> rows = new ArrayList<>();
        rows.add(GameMenu.Row.press("Best looks: Medium", ran, () -> { }));
        rows.add(GameMenu.Row.press("Best speed: Low", ran, () -> { }));
        rows.add(GameMenu.Row.press("Keep Medium", ran, () -> { }));
        return rows;
    }

    /** The first page of the menu, as GameActivity makes it. */
    private List<GameMenu.Row> rows() {
        List<GameMenu.Row> rows = new ArrayList<>();
        rows.add(GameMenu.Row.press("Resume", "Carry on playing.", () -> { }));
        rows.add(GameMenu.Row.values("Quality", Quality.MEDIUM.about, new String[] {"Low", "Medium", "High", "Best"}, () -> 1, at -> { }));
        rows.add(GameMenu.Row.press("Speed test", "Measures how fast this device runs the game on a track.", () -> { }));
        rows.add(GameMenu.Row.press("Picture", "Speed, detail, colours and the graphics driver.", () -> { }));
        rows.add(GameMenu.Row.press("Sound and controls", "Volume, vibration and on-screen controls.", () -> { }));
        rows.add(GameMenu.Row.press("Cheats", "", () -> { }));
        rows.add(GameMenu.Row.press("Exit the game", "Return to the app's main screen.", () -> { }));
        return rows;
    }
}
