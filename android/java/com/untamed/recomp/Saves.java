package com.untamed.recomp;

import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

/**
 * Packs the player's saves into one file and brings them back. Files only and nothing of Android, so that
 * scripts/test-launcher.ps1 can test it on the PC (android/tests/SavesTest.java).
 *
 * The engine keeps saves in a folder "user": PROFILE/545107DE/00000001/SAVE/, their headers, profile settings in
 * 545107DE/profile, and achievements. Its cache, its console history and downloaded content lie there too, and are
 * neither packed nor touched.
 */
final class Saves {
    /** First in every backup, with what made it. */
    static final String NOTE = "untamed-backup.txt";
    private static final String NOTE_BEGINS = "Untamed Recompiled save backup 1";
    /** Not the one of all zeros, where downloaded content lies. */
    private static final String PROFILE = "(?!0{16})[0-9A-F]{16}";
    private static final Pattern SAVE = Pattern.compile(PROFILE + "/545107DE/00000001/[^/]+/[^/]+");
    private static final Pattern ALLOWED = Pattern.compile("(" + PROFILE + "/545107DE|545107DE|achievements)(/[^/\\\\:\\x00-\\x1F]+)+");
    private static final Pattern FILES = Pattern.compile("\nfiles (\\d{1,6})\n");
    private static final String DAMAGED = "That backup is damaged or incomplete, so it wasn't used.";
    private static final long MOST_BYTES = 128L << 20;
    private static final int MOST_FILES = 4000;

    /** Its message is for the player. */
    static final class Problem extends IOException {
        Problem(String message) {
            super(message);
        }
    }

    private final File user;
    /** What a backup is unpacked to before anything is replaced. */
    private final File fresh;
    /** The saves that the last restore replaced. */
    private final File before;

    Saves(File user) {
        this(user, new File(user.getParentFile(), "user-before"));
    }

    /** With a place of its own for what a restore replaces, since each save in the list (SaveList) has its own. */
    Saves(File user, File before) {
        this.user = user;
        this.before = before;
        fresh = new File(user.getParentFile(), "user-new");
    }

    /** The backup that {@link #read} unpacked. */
    File fresh() {
        return fresh;
    }

    boolean exist() {
        return lastSaved() != 0;
    }

    /** When the game last wrote a save, or 0 when there is none. */
    long lastSaved() {
        long last = 0;
        for (String name : files(user)) {
            if (SAVE.matcher(name).matches()) {
                last = Math.max(last, new File(user, name).lastModified());
            }
        }
        return last;
    }

    boolean canUndo() {
        return hasSave(before);
    }

    /** Writes a backup. The stream stays open. */
    void pack(OutputStream to, String about) throws IOException {
        if (!exist()) {
            throw new Problem("There's no save yet. The game makes one when you start playing.");
        }
        ZipOutputStream zip = new ZipOutputStream(to);
        zip.putNextEntry(new ZipEntry(NOTE));
        zip.write((NOTE_BEGINS + "\nfiles " + packed().size() + "\n" + about + "\n").getBytes(StandardCharsets.UTF_8));
        zip.closeEntry();
        for (String name : packed()) {
            File file = new File(user, name);
            ZipEntry entry = new ZipEntry(name);
            entry.setTime(file.lastModified());
            zip.putNextEntry(entry);
            Files.copy(file.toPath(), zip);
            zip.closeEntry();
        }
        zip.finish();
        zip.flush();
    }

    /** Unpacks a backup beside the saves and checks it. Nothing of the player's is changed yet. Returns when its save was written. */
    long read(InputStream from) throws IOException {
        unpack(from, NOTE_BEGINS, Saves::isSafe, fresh);
        if (!hasSave(fresh)) {
            delete(fresh);
            throw new Problem("There's no save in that backup.");
        }
        return new Saves(fresh).lastSaved();
    }

    /** Unpacks a zip of this app's into an empty folder, or leaves nothing there. It has to begin with a note that says how many files follow. */
    static void unpack(InputStream from, String begins, java.util.function.Predicate<String> isAllowed, File to) throws IOException {
        delete(to);
        boolean isGood = false;
        try (ZipInputStream zip = new ZipInputStream(new BufferedInputStream(from))) {
            ZipEntry entry = zip.getNextEntry();
            String note = entry == null || !entry.getName().equals(NOTE) ? "" : new String(zip.readNBytes(4096), StandardCharsets.UTF_8);
            Matcher files = FILES.matcher(note);
            if (!note.startsWith(begins) || !files.find()) {
                throw new Problem("That file isn't a save backup from this app.");
            }
            byte[] piece = new byte[1 << 16];
            long bytes = 0;
            Set<String> seen = new HashSet<>();
            while ((entry = zip.getNextEntry()) != null) {
                String name = entry.getName();
                if (!isAllowed.test(name) || !seen.add(name) || seen.size() > MOST_FILES) {
                    throw new Problem("That backup has something in it that isn't a save, so it wasn't used.");
                }
                File file = new File(to, name);
                Files.createDirectories(file.getParentFile().toPath());
                try (FileOutputStream out = new FileOutputStream(file)) {
                    for (int count; (count = zip.read(piece)) > 0;) {
                        bytes += count;
                        if (bytes > MOST_BYTES) {
                            throw new Problem("That backup is far too big to be a save, so it wasn't used.");
                        }
                        out.write(piece, 0, count);
                    }
                    out.getFD().sync();
                }
                if (entry.getTime() > 0) {
                    file.setLastModified(entry.getTime());
                }
            }
            if (seen.size() != Integer.parseInt(files.group(1))) {
                throw new Problem(DAMAGED);
            }
            isGood = true;
        } catch (Problem e) {
            throw e;
        } catch (IOException | IllegalArgumentException e) {
            throw new Problem(DAMAGED);
        } finally {
            if (!isGood) {
                delete(to);
            }
        }
    }

    /** Puts what {@link #read} unpacked in the place of the saves, which are kept for {@link #undo}. */
    void restore() throws IOException {
        if (!hasSave(fresh)) {
            throw new Problem("The backup is no longer there. Choose it again.");
        }
        delete(before);
        exchange();
    }

    /** Brings back what the last restore replaced. Undoing twice is as before. */
    void undo() throws IOException {
        if (!canUndo()) {
            throw new Problem("There are no earlier saves to go back to.");
        }
        delete(fresh);
        if (!before.renameTo(fresh)) {
            throw new IOException("could not move " + before);
        }
        exchange();
    }

    void forget() {
        delete(fresh);
    }

    /** user goes to before, fresh to user. Each step is a rename, and a step that fails takes the others back. */
    private void exchange() throws IOException {
        List<File[]> moved = new ArrayList<>();
        try {
            for (File file : saveFolders(user)) {
                move(file, new File(before, file.getName()), moved);
            }
            for (File file : saveFolders(fresh)) {
                move(file, new File(user, file.getName()), moved);
            }
        } catch (IOException e) {
            for (int i = moved.size() - 1; i >= 0; i--) {
                moved.get(i)[1].renameTo(moved.get(i)[0]);
            }
            throw e;
        }
        delete(fresh);
    }

    private static void move(File from, File to, List<File[]> moved) throws IOException {
        Files.createDirectories(to.getParentFile().toPath());
        if (!from.renameTo(to)) {
            throw new IOException("could not move " + from);
        }
        moved.add(new File[] {from, to});
    }

    /** Profiles and achievements, and not the cache. */
    static List<File> saveFolders(File folder) {
        List<File> list = new ArrayList<>();
        File[] all = folder.listFiles();
        if (all != null) {
            for (File file : all) {
                if (file.isDirectory() && file.getName().matches(PROFILE + "|545107DE|achievements")) {
                    list.add(file);
                }
            }
        }
        return list;
    }

    static boolean isSafe(String name) {
        if (!ALLOWED.matcher(name).matches()) {
            return false;
        }
        for (String part : name.split("/")) {
            if (part.equals(".") || part.equals("..")) {
                return false;
            }
        }
        return true;
    }

    static boolean hasSave(File folder) {
        for (String name : files(folder)) {
            if (SAVE.matcher(name).matches()) {
                return true;
            }
        }
        return false;
    }

    List<String> packed() {
        List<String> list = files(user);
        list.removeIf(name -> !ALLOWED.matcher(name).matches());
        return list;
    }

    /** All files in the save folders of this one, by their paths in it. */
    private static List<String> files(File folder) {
        List<String> list = new ArrayList<>();
        for (File top : saveFolders(folder)) {
            collect(top, top.getName(), list);
        }
        return list;
    }

    private static void collect(File folder, String path, List<String> list) {
        File[] all = folder.listFiles();
        if (all == null) {
            return;
        }
        java.util.Arrays.sort(all);
        for (File file : all) {
            if (file.isDirectory()) {
                collect(file, path + "/" + file.getName(), list);
            } else {
                list.add(path + "/" + file.getName());
            }
        }
    }

    static void delete(File file) {
        File[] all = file.listFiles();
        if (all != null) {
            for (File inside : all) {
                delete(inside);
            }
        }
        file.delete();
    }

    /** Whether a written backup can be read back whole, with as many files as were packed. */
    void check(InputStream from) throws IOException {
        check(from, 1 + packed().size());
    }

    static void check(InputStream from, int expected) throws IOException {
        int count = 0;
        try (ZipInputStream zip = new ZipInputStream(new BufferedInputStream(from))) {
            while (zip.getNextEntry() != null) {
                zip.transferTo(OutputStream.nullOutputStream());
                count++;
            }
        }
        if (count != expected) {
            throw new IOException(count + " files instead of " + expected);
        }
    }
}
