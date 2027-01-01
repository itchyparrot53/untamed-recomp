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
import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** The player's saves: which one to play, copies, new careers, and backups in a file of their choice. */
public final class SavesActivity extends Activity {
    private static final int WRITE = 1;
    private static final int READ = 2;
    private static final int WRITE_ALL = 3;
    private static final String ASKED = "asked";

    private Prefs prefs;
    private SaveList list;
    /** The save that a file is being chosen for. */
    private String asked = SaveList.FIRST;
    /** What is in each save, by its id, once it has been read. */
    private final Map<String, String> inside = new HashMap<>();
    private LinearLayout page;
    private String notice = "";
    private boolean isProblem;
    private boolean isBusy;
    private long backupFrom;

    private interface Work {
        /** Returns what to tell the player. */
        String run() throws IOException;
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = new Prefs(this);
        list = Prefs.saveList(this);
        if (state != null) {
            asked = state.getString(ASKED, SaveList.FIRST);
        }
        page = Ui.column(this);
        int side = Ui.dp(this, 32);
        page.setPadding(side, Ui.dp(this, 20), side, Ui.dp(this, 20));
        ScrollView scroll = new ScrollView(this);
        scroll.setFocusable(false);
        scroll.addView(page);
        Ui.showPage(this, scroll);
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putString(ASKED, asked);
    }

    @Override
    protected void onResume() {
        super.onResume();
        show();
        look();
    }

    /** Reads when the saves were played, away from the screen's own thread. */
    private void look() {
        new Thread(() -> {
            Map<String, String> found = new HashMap<>();
            try {
                for (SaveList.Save save : list.list()) {
                    found.put(save.id, tell(save));
                }
            } catch (IOException | RuntimeException e) {
                android.util.Log.w("untamed", "could not look into the saves", e);
            }
            runOnUiThread(() -> {
                if (!isDestroyed() && !inside.equals(found)) {
                    inside.clear();
                    inside.putAll(found);
                    if (!isBusy) {
                        show();
                    }
                }
            });
        }, "saves").start();
    }

    private String tell(SaveList.Save save) {
        long last = list.files(save).lastSaved();
        if (last == 0) {
            return "Not started yet";
        }
        return "Last played " + day(last);
    }

    private void show() {
        page.removeAllViews();
        page.addView(Ui.heading(this, "Saves"));
        page.addView(Ui.text(this, "Keep several saves side by side: a copy to try things out, or a new one from the start. The game saves automatically to the one "
                + "you're playing.", 14, Ui.TEXT), Ui.wide(this, 4));
        List<SaveList.Save> saves;
        SaveList.Save now;
        try {
            saves = list.list();
            now = list.playing();
        } catch (IOException e) {
            android.util.Log.w("untamed", "the list of saves is not in order", e);
            addCard(Ui.text(this, "The app can't open your saves right now. They're still there. Check that there's enough free storage, restart your device and try "
                    + "again.", 15, Ui.WARNING));
            Button back = Ui.secondary(this, "Back", this::finish);
            page.addView(back, Ui.wide(this, 8));
            back.requestFocus();
            return;
        }
        Saves files = list.files(now);
        long saved = files.lastSaved();
        long backup = prefs.lastBackup(now.id);
        addCard(Ui.text(this, "Playing now: " + now.name + "\n" + (saved == 0 ? "No save yet. The game makes one when you start playing."
                : inside.getOrDefault(now.id, "Last played " + day(saved)) + ".\n"
                + (backup == 0 ? "No backup yet." : "Last backup " + day(backup) + (backup < saved ? ". You've played since then." : "."))), 15, Ui.WHITE));
        if (!notice.isEmpty()) {
            TextView view = Ui.text(this, notice, 15, isProblem ? Ui.WARNING : Ui.GOLD_LIGHT);
            view.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
            addCard(view);
        }
        Button first = null;
        if (!isBusy) {
            page.addView(Ui.label(this, "Your saves"), Ui.wide(this, 16));
            for (SaveList.Save save : saves) {
                Button button = Ui.secondary(this, (save.isPlaying ? "✓ " : "") + save.name, () -> askAbout(save));
                page.addView(button, Ui.wide(this, 8));
                if (!save.isPlaying) {
                    page.addView(Ui.text(this, inside.getOrDefault(save.id, ""), 13, Ui.QUIET), Ui.wide(this, 2));
                }
                first = first == null ? button : first;
            }
            if (saved != 0) {
                page.addView(Ui.secondary(this, "Make a copy of " + now.name, () -> copy(now)), Ui.wide(this, 16));
            }
            page.addView(Ui.secondary(this, "Start a new save", this::askNew), Ui.wide(this, saved != 0 ? 8 : 16));

            page.addView(Ui.label(this, "Backups"), Ui.wide(this, 20));
            page.addView(Ui.text(this, "Updating the app keeps your saves, but uninstalling the app deletes them all. A backup is one small file that you can keep "
                    + "anywhere, and it works on other devices too.", 13, Ui.QUIET), Ui.wide(this, 4));
            if (saved != 0) {
                page.addView(Ui.primary(this, saves.size() > 1 ? "BACK UP " + now.name.toUpperCase(Locale.ROOT) : "BACK UP NOW", () -> chooseWhere(now)), Ui.wide(this, 10));
            }
            if (saves.size() > 1) {
                page.addView(Ui.secondary(this, "Back up all saves", this::chooseWhereForAll), Ui.wide(this, 8));
            }
            page.addView(Ui.secondary(this, "Restore a backup", this::chooseBackup), Ui.wide(this, 8));
            if (files.canUndo()) {
                page.addView(Ui.secondary(this, "Undo the last restore", this::askUndo), Ui.wide(this, 8));
            }
        }
        Button back = Ui.secondary(this, "Back", this::finish);
        page.addView(back, Ui.wide(this, 16));
        (first == null ? back : first).requestFocus();
    }

    /** What can be done with one of them. */
    private void askAbout(SaveList.Save save) {
        List<Ui.Answer> answers = new ArrayList<>();
        boolean hasSave = list.files(save).exist();
        if (!save.isPlaying) {
            answers.add(new Ui.Answer("Play this save", () -> play(save)));
        }
        if (hasSave) {
            answers.add(new Ui.Answer("Make a copy", () -> copy(save)));
        }
        answers.add(new Ui.Answer("Rename", () -> askName(save)));
        if (hasSave) {
            answers.add(new Ui.Answer("Back up", () -> chooseWhere(save)));
        }
        if (!save.isPlaying) {
            answers.add(new Ui.Answer("Delete", () -> askDelete(save)));
        }
        answers.add(new Ui.Answer("Cancel", null));
        Ui.ask(this, save.name, (save.isPlaying ? "You're playing this one. " : "") + inside.getOrDefault(save.id, hasSave ? "" : "Not started yet") + ".",
                answers.toArray(new Ui.Answer[0]));
    }

    private void play(SaveList.Save save) {
        if (!isGameInTheWay()) {
            work("Changing saves…", () -> {
                list.play(save.id);
                Cheats.forget(this);
                return "You're playing " + save.name + " now. It has cheat switches of its own.";
            }, null);
        }
    }

    private void copy(SaveList.Save save) {
        if (!isGameInTheWay()) {
            work("Making a copy…", () -> {
                SaveList.Save copy = list.copy(save.id);
                Cheats.copy(this, save.id, copy.id);
                prefs.setLastBackup(copy.id, 0);
                return copy.name + " is ready. You're still playing " + list.playing().name + ". Choose " + copy.name + " below to play it or to rename it.";
            }, null);
        }
    }

    private void askNew() {
        if (!isGameInTheWay()) {
            Ui.ask(this, "Start a new save?", "The game starts from the beginning in a save of its own. The one you're playing now stays in the list, and you can go back "
                            + "to it whenever you like.",
                    new Ui.Answer("Start a new save", () -> work("Making a new save…", () -> {
                        SaveList.Save save = list.create();
                        Cheats.forget(this, save.id);
                        prefs.setLastBackup(save.id, 0);
                        list.play(save.id);
                        Cheats.forget(this);
                        return "You're playing " + save.name + " now. Start the game to begin.";
                    }, null)),
                    new Ui.Answer("Cancel", null));
        }
    }

    private void askName(SaveList.Save save) {
        Ui.askWords(this, "Rename " + save.name, "Up to 30 letters.", save.name, "Rename", name -> work("Renaming…", () -> {
            list.rename(save.id, name);
            return "";
        }, null));
    }

    private void askDelete(SaveList.Save save) {
        Ui.ask(this, "Delete " + save.name + "?", inside.getOrDefault(save.id, "") + ".\nThis can't be undone. Back it up first if you might want it again.",
                new Ui.Answer("Keep it", null),
                new Ui.Answer("Delete it for good", () -> work("Deleting…", () -> {
                    list.delete(save.id);
                    Cheats.forget(this, save.id);
                    prefs.setLastBackup(save.id, 0);
                    return save.name + " is deleted.";
                }, null)));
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

    private void chooseWhere(SaveList.Save save) {
        if (!isGameInTheWay()) {
            asked = save.id;
            String name = save.id.equals(SaveList.FIRST) && save.name.equals("My save") ? "" : " " + save.name.replaceAll("[^\\p{L}\\p{N} ._-]", "_");
            chooseWhere("Untamed save" + name + " " + LocalDate.now() + ".zip", WRITE);
        }
    }

    private void chooseWhereForAll() {
        if (!isGameInTheWay()) {
            chooseWhere("Untamed saves, all " + LocalDate.now() + ".zip", WRITE_ALL);
        }
    }

    private void chooseWhere(String name, int request) {
        choose(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("application/zip").putExtra(Intent.EXTRA_TITLE, name), request);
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
        if (request == WRITE || request == WRITE_ALL) {
            work("Writing the backup…", () -> write(file, request == WRITE_ALL), null);
        } else if (request == READ) {
            work("Reading the backup…", () -> read(file), said -> {
                if (said.isEmpty()) {
                    askRestore();
                } else {
                    tell(said, false);
                }
            });
        }
    }

    private String write(Uri file, boolean all) throws IOException {
        List<SaveList.Save> saves = list.list();
        saves.removeIf(save -> all ? !list.files(save).exist() : !save.id.equals(asked));
        if (saves.isEmpty()) {
            throw new Saves.Problem("There's no save to back up.");
        }
        String about = "app " + Updates.installed(this);
        try {
            int count;
            try (OutputStream out = getContentResolver().openOutputStream(file, "wt")) {
                if (out == null) {
                    throw new IOException("no file");
                }
                if (all) {
                    count = list.packAll(out, about);
                } else {
                    Saves files = list.files(saves.get(0));
                    files.pack(out, about);
                    count = 1 + files.packed().size();
                }
            }
            // Read back from where it lies, so that a full card or a lost connection does not pass for a backup.
            try (InputStream in = getContentResolver().openInputStream(file)) {
                if (in == null) {
                    throw new IOException("no data");
                }
                Saves.check(in, count);
            }
        } catch (IOException | RuntimeException e) {
            try {
                DocumentsContract.deleteDocument(getContentResolver(), file);
            } catch (IOException | RuntimeException left) {
                android.util.Log.w("untamed", "a broken backup is left", left);
            }
            throw e;
        }
        for (SaveList.Save save : saves) {
            prefs.setLastBackup(save.id, System.currentTimeMillis());
        }
        return (all ? "Backup of " + saves.size() + (saves.size() == 1 ? " save" : " saves") : "Backup of " + saves.get(0).name) + " made and checked: "
                + Prefs.nameOf(this, file.toString());
    }

    /** Unpacks a backup. One of all saves is added to the list. Of one save it only says when it is from, for the question that follows. */
    private String read(Uri file) throws IOException {
        try (InputStream in = getContentResolver().openInputStream(file)) {
            if (in == null) {
                throw new IOException("no data");
            }
            BufferedInputStream from = new BufferedInputStream(in);
            if (SaveList.isOfAll(from)) {
                List<String> names = list.addAll(from);
                for (SaveList.Save save : list.list()) {
                    if (names.contains(save.name)) {
                        Cheats.forget(this, save.id);
                        prefs.setLastBackup(save.id, 0);
                    }
                }
                return "Added to your saves: " + String.join(", ", names) + ". The saves you had are still there.";
            }
            backupFrom = list.files(list.playing()).read(from);
            return "";
        }
    }

    private void askRestore() {
        SaveList.Save now;
        try {
            now = list.playing();
        } catch (IOException e) {
            tell("The app can't open your saves right now.", true);
            return;
        }
        Saves files = list.files(now);
        if (!files.exist()) {
            restore();
            return;
        }
        tell("", false);
        Ui.ask(this, "Restore this backup?", "This backup was last saved " + day(backupFrom) + ". You can add it to the list as a save of its own, or let it replace " + now.name
                        + ", which was last saved " + day(files.lastSaved()) + ". You can undo replacing it.",
                new Ui.Answer("Add it to the list", () -> work("Adding…", () -> {
                    SaveList.Save added = list.adopt(files.fresh(), "Backup");
                    Cheats.forget(this, added.id);
                    prefs.setLastBackup(added.id, 0);
                    return added.name + " is in the list now. Choose it to play it or to rename it.";
                }, null)),
                new Ui.Answer("Replace " + now.name, this::restore),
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
                look();
                if (isBad || then == null) {
                    tell(last, isBad);
                } else {
                    then.accept(last);
                }
            });
        }, "saves").start();
    }
}
