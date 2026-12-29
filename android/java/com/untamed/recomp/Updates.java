package com.untamed.recomp;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.util.Log;
import android.widget.Toast;
import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Asks GitHub which version is the newest, at most once a day, and tells the player about a newer one. It sends nothing
 * about the player or the device, and installs nothing: the browser fetches the file, and Android asks as always.
 */
final class Updates {
    static final String PAGE = "https://github.com/itchyparrot53/untamed-recomp/releases/latest";
    private static final String FILE = PAGE + "/download/Untamed.apk";
    private static final Pattern VERSION = Pattern.compile("(\\d+)\\.(\\d+)\\.(\\d+)");
    private static final long PAUSE = TimeUnit.HOURS.toMillis(20);

    private Updates() {
    }

    static String installed(Context context) {
        try {
            return context.getPackageManager().getPackageInfo(context.getPackageName(), 0).versionName;
        } catch (PackageManager.NameNotFoundException e) {
            return "";
        }
    }

    /** The newer version that is known of, or null. */
    static String newer(Context context, Prefs prefs) {
        String newest = prefs.newestVersion();
        return number(newest) > number(installed(context)) ? newest : null;
    }

    /** 1.2.3 as 10203, as in Android's own number of the app. 0 for anything else. */
    private static long number(String version) {
        Matcher parts = VERSION.matcher(version);
        return parts.matches() ? Long.parseLong(parts.group(1)) * 10000 + Long.parseLong(parts.group(2)) * 100 + Long.parseLong(parts.group(3)) : 0;
    }

    /** Looks if the last time is long ago, then calls back on the main thread. Without a connection nothing happens. */
    static void lookNowAndThen(Activity screen, Prefs prefs, Runnable then) {
        long since = System.currentTimeMillis() - prefs.lookedAt();
        if (prefs.isOn(Prefs.UPDATES) && (since > PAUSE || since < 0)) {
            look(screen, prefs, isFound -> then.run());
        }
    }

    /** Looks now. Says whether GitHub answered. */
    static void look(Activity screen, Prefs prefs, Consumer<Boolean> then) {
        new Thread(() -> {
            String newest = ask();
            screen.runOnUiThread(() -> {
                if (newest != null) {
                    prefs.setNewestVersion(newest);
                }
                if (!screen.isDestroyed()) {
                    then.accept(newest != null);
                }
            });
        }, "updates").start();
    }

    /** GitHub sends whoever asks for the latest release on to the page of its version. That address is all we need. */
    private static String ask() {
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL(PAGE).openConnection();
            connection.setRequestMethod("HEAD");
            connection.setInstanceFollowRedirects(false);
            // Android's own would name the device.
            connection.setRequestProperty("User-Agent", "untamed-recomp");
            connection.setConnectTimeout(10000);
            connection.setReadTimeout(10000);
            String to = connection.getHeaderField("Location");
            int at = to == null ? -1 : to.lastIndexOf("/releases/tag/v");
            String version = at < 0 ? "" : to.substring(at + "/releases/tag/v".length());
            return VERSION.matcher(version).matches() ? version : null;
        } catch (IOException e) {
            Log.i("untamed", "no answer about updates: " + e);
            return null;
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    static void recommend(Activity screen, String version) {
        Ui.ask(new AlertDialog.Builder(screen, R.style.Question)
                .setTitle("Version " + version + " is out")
                .setMessage("You have " + installed(screen) + ". Download it and open the file to update. Your saves and settings stay. "
                        + "Your device may have to build the game again, once.")
                .setPositiveButton("Download", (dialog, which) -> open(screen, FILE))
                .setNeutralButton("What's new", (dialog, which) -> open(screen, PAGE))
                .setNegativeButton("Later", null));
    }

    private static void open(Activity screen, String address) {
        try {
            screen.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(address)));
        } catch (ActivityNotFoundException e) {
            Toast.makeText(screen, "There is no browser here. Go to " + PAGE, Toast.LENGTH_LONG).show();
        }
    }
}
