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
    private int limit = 1;
    private int upscale = 1;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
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
            menu.open(new GameMenu.Page("Picture", this::rows));
        } else {
            TouchPad pad = new TouchPad(this, (buttons, left, right, leftX, leftY, rightX, rightY) -> { });
            layer.addView(pad, Ui.MATCH, Ui.MATCH);
        }
        Ui.show(this, layer);
    }

    private List<GameMenu.Row> rows() {
        List<GameMenu.Row> rows = new ArrayList<>();
        rows.add(GameMenu.Row.values("Quality", Quality.MEDIUM.about, new String[] {"Low", "Medium", "High", "Best"}, () -> 1, at -> { }));
        rows.add(GameMenu.Row.values("Most frames per second", "Fewer frames keep the device cooler and the battery longer. Changes at once.",
                new String[] {"30", "60"}, () -> limit, at -> limit = at));
        rows.add(GameMenu.Row.values("Cleaner edges", "Enlarges the picture along its edges.", new String[] {"Off", "On"}, () -> upscale, at -> upscale = at));
        rows.add(GameMenu.Row.press("Restart the game", "For the changes that wait for it.", () -> { }));
        return rows;
    }
}
