package com.untamed.recomp;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.provider.DocumentsContract;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.time.LocalDate;
import java.time.ZoneId;

/** Copies the player's saves to a file of their choice, and brings them back from one. */
public final class SavesActivity extends Activity {
    private static final int WRITE = 1;
    private static final int READ = 2;

    private Prefs prefs;
    private LinearLayout page;
    private String notice = "";
    private boolean isProblem;
    private boolean isBusy;

    private interface Work {
        /** Returns what to tell the player. */
        String run() throws IOException;
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = new Prefs(this);
        page = Ui.column(this);
        int side = Ui.dp(this, 32);
        page.setPadding(side, Ui.dp(this, 20), side, Ui.dp(this, 20));
        ScrollView scroll = new ScrollView(this);
        scroll.setFocusable(false);
        scroll.addView(page);
        Ui.showPage(this, scroll);
    }

    @Override
    protected void onResume() {
        super.onResume();
        show();
    }

    private void show() {
        Saves saves = Prefs.saves(this);
        long saved = saves.lastSaved();
        long backup = prefs.lastBackup();
        page.removeAllViews();
        page.addView(Ui.heading(this, "Saves"));
        page.addView(Ui.text(this, "The game saves automatically to this app's own folder. Updating the app keeps your progress, but uninstalling "
                + "the app deletes it. A backup is one small file that you can keep anywhere, and it works on other devices too.", 14, Ui.TEXT), Ui.wide(this, 4));
        TextView now = Ui.text(this, (saved == 0 ? "No save on this device yet." : "Last saved " + day(saved) + ".") + "\n"
                + (backup == 0 ? "No backup yet." : "Last backup " + day(backup) + (backup < saved ? ". You've played since then." : ".")), 15, Ui.WHITE);
        addCard(now);
        if (!notice.isEmpty()) {
            TextView view = Ui.text(this, notice, 15, isProblem ? Ui.WARNING : Ui.GOLD_LIGHT);
            view.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
            addCard(view);
        }
        Button first = null;
        if (!isBusy) {
            if (saved != 0) {
                first = Ui.primary(this, "BACK UP NOW", this::chooseWhere);
                page.addView(first, Ui.wide(this, 14));
            }
            Button restore = Ui.secondary(this, "Restore a backup", this::chooseBackup);
            page.addView(restore, Ui.wide(this, 8));
            first = first == null ? restore : first;
            if (saves.canUndo()) {
                page.addView(Ui.secondary(this, "Undo the last restore", this::askUndo), Ui.wide(this, 8));
            }
        }
        Button back = Ui.secondary(this, "Back", this::finish);
        page.addView(back, Ui.wide(this, 8));
        (first == null ? back : first).requestFocus();
    }

    private void addCard(TextView view) {
        view.setBackground(Ui.card(this));
        int inside = Ui.dp(this, 12);
        view.setPadding(inside, inside, inside, inside);
        page.addView(view, Ui.wide(this, 10));
    }

    private static String day(long time) {
        return Played.day(time, System.currentTimeMillis(), ZoneId.systemDefault());
    }

    private void tell(String what, boolean problem) {
        notice = what;
        isProblem = problem;
        show();
    }

    /** A running game writes its save whenever it likes, and would write over a restored one. */
    private boolean isGameInTheWay() {
        if (Prefs.isGameRunning(this)) {
            tell("The game is still running. Open its menu, choose Exit the game, then come back.", true);
            return true;
        }
        return false;
    }

    private void chooseWhere() {
        if (!isGameInTheWay()) {
            choose(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("application/zip")
                    .putExtra(Intent.EXTRA_TITLE, "Untamed save " + LocalDate.now() + ".zip"), WRITE);
        }
    }

    private void chooseBackup() {
        if (!isGameInTheWay()) {
            choose(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), READ);
        }
    }

    private void choose(Intent what, int request) {
        // Opens in Downloads and not among the files used last. Only a wish: a device without that place opens where it likes.
        what.putExtra(DocumentsContract.EXTRA_INITIAL_URI, DocumentsContract.buildDocumentUri("com.android.externalstorage.documents", "primary:Download"));
        try {
            startActivityForResult(what, request);
        } catch (ActivityNotFoundException e) {
            tell("This device doesn't have a Files app to choose a file with.", true);
        }
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (result != RESULT_OK || data == null || data.getData() == null || isGameInTheWay()) {
            return;
        }
        Uri file = data.getData();
        if (request == WRITE) {
            work("Writing the backup…", () -> write(file), null);
        } else if (request == READ) {
            work("Reading the backup…", () -> {
                try (InputStream in = getContentResolver().openInputStream(file)) {
                    if (in == null) {
                        throw new IOException("no data");
                    }
                    return "This backup is from " + day(Prefs.saves(this).read(in)) + ".";
                }
            }, this::askRestore);
        }
    }

    private String write(Uri file) throws IOException {
        Saves saves = Prefs.saves(this);
        try {
            try (OutputStream out = getContentResolver().openOutputStream(file, "wt")) {
                if (out == null) {
                    throw new IOException("no file");
                }
                saves.pack(out, "app " + Updates.installed(this));
            }
            // Read back from where it lies, so that a full card or a lost connection does not pass for a backup.
            try (InputStream in = getContentResolver().openInputStream(file)) {
                if (in == null) {
                    throw new IOException("no data");
                }
                saves.check(in);
            }
        } catch (IOException | RuntimeException e) {
            try {
                DocumentsContract.deleteDocument(getContentResolver(), file);
            } catch (IOException | RuntimeException left) {
                android.util.Log.w("untamed", "a broken backup is left", left);
            }
            throw e;
        }
        prefs.setLastBackup(System.currentTimeMillis());
        return "Backup made and checked: " + Prefs.nameOf(this, file.toString());
    }

    private void askRestore(String about) {
        Saves saves = Prefs.saves(this);
        if (!saves.exist()) {
            restore();
            return;
        }
        tell("", false);
        Ui.ask(this, "Restore this backup?", about + " It will replace the saves on this device, which were last saved " + day(saves.lastSaved())
                        + ". You can undo this afterwards.",
                new Ui.Answer("Restore the backup", this::restore),
                new Ui.Answer("Cancel", null));
    }

    private void restore() {
        if (!isGameInTheWay()) {
            work("Restoring…", () -> {
                Prefs.saves(this).restore();
                Cheats.forget(this);
                return "Restored. The game will carry on from this save.";
            }, null);
        }
    }

    private void askUndo() {
        if (!isGameInTheWay()) {
            Ui.ask(this, "Undo the last restore?", "This puts back the saves you had before it. You can swap them again if you change your "
                    + "mind.",
                    new Ui.Answer("Undo the restore", () -> work("Putting your saves back…", () -> {
                        Prefs.saves(this).undo();
                        Cheats.forget(this);
                        return "Done. The saves you had before the last restore are back.";
                    }, null)),
                    new Ui.Answer("Cancel", null));
        }
    }

    /** Files that another app gives may be slow, so never on the screen's own thread. */
    private void work(String what, Work work, java.util.function.Consumer<String> then) {
        if (isBusy) {
            return;
        }
        isBusy = true;
        tell(what, false);
        new Thread(() -> {
            String said = "";
            boolean failed = false;
            try {
                said = work.run();
            } catch (Saves.Problem e) {
                said = e.getMessage();
                failed = true;
            } catch (IOException | RuntimeException e) {
                android.util.Log.w("untamed", "saves", e);
                said = "That didn't work. Check that there's enough free storage and that the app can use that folder. Your saves haven't been "
                        + "changed.";
                failed = true;
            }
            String last = said;
            boolean isBad = failed;
            runOnUiThread(() -> {
                isBusy = false;
                if (isDestroyed()) {
                    return;
                }
                if (isBad || then == null) {
                    tell(last, isBad);
                } else {
                    then.accept(last);
                }
            });
        }, "saves").start();
    }
}
