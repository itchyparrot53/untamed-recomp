package com.untamed.recomp;

import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

/**
 * Several saves, of which the game sees one. Files only and nothing of Android, so that scripts/test-saves.ps1 can test it on the
 * PC (android/tests/SaveListTest.java).
 *
 * The one being played lies where the engine looks for it, in "user". Each save has a folder in "saves" beside that, named by a
 * number, with its name in it, and with its files in "data" while another one is played. The save that a player had before there
 * was a list is number 1, and stays where it is.
 *
 * To play another one, folders are only renamed. A note says how far that is, so that the next start of the app finishes a switch
 * that was cut off ({@link #recover}).
 */
final class SaveList {
    static final String FIRST = "1";
    private static final String NAME = "name.txt";
    private static final String DATA = "data";
    private static final String ALL_BEGINS = "Untamed Recompiled backup of all saves 1";
    private static final Pattern ID = Pattern.compile("[1-9][0-9]{0,5}");
    private static final int MOST_LETTERS = 30;

    /** One line of the list. */
    static final class Save {
        final String id;
        final String name;
        final boolean isPlaying;
        /** What holds its profile folders, as "user" does for the one being played. */
        final File folder;

        Save(String id, String name, boolean isPlaying, File folder) {
            this.id = id;
            this.name = name;
            this.isPlaying = isPlaying;
            this.folder = folder;
        }
    }

    private final File user;
    private final File all;
    private final File playing;
    /** While a switch is under way: "away", "in" or "back", the save that was played and the one to play. */
    private final File change;

    SaveList(File user) {
        this.user = user;
        all = new File(user.getParentFile(), "saves");
        playing = new File(all, "playing.txt");
        change = new File(all, "change.txt");
    }

    /** The save that the game plays. */
    Save playing() throws IOException {
        String id = playingId();
        return new Save(id, nameOf(id), true, user);
    }

    /** All of them, in the order in which they were made. */
    List<Save> list() throws IOException {
        String now = playingId();
        List<Save> list = new ArrayList<>();
        for (String id : ids()) {
            boolean isPlaying = id.equals(now);
            list.add(new Save(id, nameOf(id), isPlaying, isPlaying ? user : data(id)));
        }
        return list;
    }

    private Save find(String id) throws IOException {
        for (Save save : list()) {
            if (save.id.equals(id)) {
                return save;
            }
        }
        throw new Saves.Problem("That save is no longer there.");
    }

    /** The files of one of them, for backups. What a restore replaced is kept for each save by itself. */
    Saves files(Save save) {
        return new Saves(save.folder, save.id.equals(FIRST) ? new File(user.getParentFile(), "user-before") : new File(folder(save.id), "before"));
    }

    /** Makes a copy, which is not played yet. */
    Save copy(String id) throws IOException {
        Save from = find(id);
        if (!Saves.hasSave(from.folder)) {
            throw new Saves.Problem("There's nothing to copy yet. The game saves for the first time when you start playing.");
        }
        File half = empty("half");
        for (File top : Saves.saveFolders(from.folder)) {
            copy(top, new File(new File(half, DATA), top.getName()));
        }
        return add(half, unused("Copy", 2));
    }

    /** Adds a save that has not begun, which is not played yet. */
    Save create() throws IOException {
        File half = empty("half");
        Files.createDirectories(new File(half, DATA).toPath());
        return add(half, unused("New save", 1));
    }

    /** Adds the save folders in this folder, such as an unpacked backup, as a save of their own. */
    Save adopt(File from, String name) throws IOException {
        File half = empty("half");
        moveAll(from, new File(half, DATA));
        Saves.delete(from);
        return add(half, unused(clean(name), 1));
    }

    private Save add(File half, String name) throws IOException {
        write(new File(half, NAME), name);
        playingId();
        int last = 0;
        for (String id : ids()) {
            last = Math.max(last, Integer.parseInt(id));
        }
        String id = String.valueOf(last + 1);
        rename(half, folder(id));
        return find(id);
    }

    void rename(String id, String name) throws IOException {
        Save save = find(id);
        String clean = clean(name);
        if (clean.isEmpty()) {
            throw new Saves.Problem("A save needs a name, so it's still called " + save.name + ".");
        }
        for (Save other : list()) {
            if (!other.id.equals(id) && other.name.equalsIgnoreCase(clean)) {
                throw new Saves.Problem("You already have a save called " + other.name + ".");
            }
        }
        write(new File(folder(id), NAME), clean);
    }

    /** Never the one being played. */
    void delete(String id) throws IOException {
        if (find(id).isPlaying) {
            throw new Saves.Problem("You're playing this save. Play another one first, then delete it.");
        }
        // Out of the list in one step, so that none is ever half there.
        File gone = empty("gone");
        rename(folder(id), gone);
        Saves.delete(gone);
    }

    /** Puts another save where the game looks for it. The game must not be running. */
    void play(String id) throws IOException {
        Save to = find(id);
        if (to.isPlaying) {
            return;
        }
        String now = playingId();
        setAside(now);
        write(change, "away " + now + " " + id);
        try {
            moveAll(user, data(now));
        } catch (IOException e) {
            Files.deleteIfExists(change.toPath());
            Saves.delete(data(now));
            throw e;
        }
        write(change, "in " + now + " " + id);
        try {
            moveAll(data(id), user);
        } catch (IOException e) {
            write(change, "back " + now + " " + id);
            recover();
            throw e;
        }
        finish(id);
    }

    /** The one being played has nothing in the list. Should there be something all the same, it is kept beside it, out of the way. */
    private void setAside(String id) throws IOException {
        if (Saves.saveFolders(data(id)).isEmpty()) {
            Saves.delete(data(id));
            return;
        }
        int number = 1;
        while (new File(folder(id), "left-" + number).exists()) {
            number++;
        }
        rename(data(id), new File(folder(id), "left-" + number));
    }

    private void finish(String id) throws IOException {
        write(playing, id);
        Saves.delete(data(id));
        Files.deleteIfExists(change.toPath());
    }

    /** Finishes a switch that was cut off. Before anything else is done with the saves, and before the game starts. */
    void recover() throws IOException {
        if (!change.exists()) {
            return;
        }
        String[] words = read(change).split(" ");
        if (words.length != 3 || !ID.matcher(words[1]).matches() || !ID.matcher(words[2]).matches()) {
            throw new IOException("unknown change of saves: " + String.join(" ", words));
        }
        String from = words[1];
        String to = words[2];
        switch (words[0]) {
            case "back":
                moveAll(data(from), user);
                finish(from);
                return;
            case "away":
                moveAll(user, data(from));
                write(change, "in " + from + " " + to);
                break;
            case "in":
                break;
            default:
                throw new IOException("unknown change of saves: " + words[0]);
        }
        moveAll(data(to), user);
        finish(to);
    }

    /** Writes one backup with every save that has something in it. Returns how many files it has, with the note. */
    int packAll(OutputStream to, String about) throws IOException {
        List<Save> saves = list();
        saves.removeIf(save -> !Saves.hasSave(save.folder));
        if (saves.isEmpty()) {
            throw new Saves.Problem("There's no save yet. The game makes one when you start playing.");
        }
        int count = 0;
        for (Save save : saves) {
            count += 1 + files(save).packed().size();
        }
        ZipOutputStream zip = new ZipOutputStream(to);
        zip.putNextEntry(new ZipEntry(Saves.NOTE));
        zip.write((ALL_BEGINS + "\nfiles " + count + "\n" + about + "\n").getBytes(StandardCharsets.UTF_8));
        zip.closeEntry();
        for (Save save : saves) {
            zip.putNextEntry(new ZipEntry(save.id + "/" + NAME));
            zip.write(save.name.getBytes(StandardCharsets.UTF_8));
            zip.closeEntry();
            for (String path : files(save).packed()) {
                File file = new File(save.folder, path);
                ZipEntry entry = new ZipEntry(save.id + "/" + path);
                entry.setTime(file.lastModified());
                zip.putNextEntry(entry);
                Files.copy(file.toPath(), zip);
                zip.closeEntry();
            }
        }
        zip.finish();
        zip.flush();
        return count + 1;
    }

    /** Whether a file is a backup of all saves. Leaves the stream where it was. */
    static boolean isOfAll(BufferedInputStream from) throws IOException {
        from.mark(1 << 16);
        byte[] start = from.readNBytes(1 << 12);
        from.reset();
        try (ZipInputStream zip = new ZipInputStream(new java.io.ByteArrayInputStream(start))) {
            ZipEntry entry = zip.getNextEntry();
            return entry != null && entry.getName().equals(Saves.NOTE)
                    && new String(zip.readNBytes(ALL_BEGINS.length()), StandardCharsets.UTF_8).equals(ALL_BEGINS);
        } catch (IOException | IllegalArgumentException e) {
            return false;
        }
    }

    /** Adds every save of such a backup to the list, beside those that are there. Returns their names. */
    List<String> addAll(InputStream from) throws IOException {
        File many = new File(all, "many");
        Saves.unpack(from, ALL_BEGINS, SaveList::isOfOne, many);
        List<String> names = new ArrayList<>();
        try {
            File[] each = many.listFiles();
            if (each == null || each.length == 0) {
                throw new Saves.Problem("There's no save in that backup.");
            }
            java.util.Arrays.sort(each, java.util.Comparator.comparingInt((File one) -> Integer.parseInt(one.getName())));
            for (File one : each) {
                if (!Saves.hasSave(one)) {
                    throw new Saves.Problem("There's a save missing from that backup, so it wasn't used.");
                }
            }
            for (File one : each) {
                File name = new File(one, NAME);
                names.add(adopt(one, name.exists() ? read(name) : "").name);
            }
        } finally {
            Saves.delete(many);
        }
        return names;
    }

    private static boolean isOfOne(String name) {
        int slash = name.indexOf('/');
        return slash > 0 && ID.matcher(name.substring(0, slash)).matches()
                && (name.substring(slash + 1).equals(NAME) || Saves.isSafe(name.substring(slash + 1)));
    }

    // Files

    private File folder(String id) {
        return new File(all, id);
    }

    private File data(String id) {
        return new File(folder(id), DATA);
    }

    private List<String> ids() {
        List<String> ids = new ArrayList<>();
        String[] names = all.list();
        if (names != null) {
            for (String name : names) {
                if (ID.matcher(name).matches() && folder(name).isDirectory()) {
                    ids.add(name);
                }
            }
        }
        ids.sort(java.util.Comparator.comparingInt(Integer::parseInt));
        return ids;
    }

    /** Makes the list the first time, with what the player has as its first save. */
    private String playingId() throws IOException {
        recover();
        if (playing.exists()) {
            String id = read(playing);
            if (ID.matcher(id).matches() && folder(id).isDirectory()) {
                return id;
            }
        }
        // Never made, or lost: it is the one whose files are not in the list.
        String found = null;
        int last = 0;
        for (String id : ids()) {
            last = Math.max(last, Integer.parseInt(id));
            if (found == null && !data(id).exists()) {
                found = id;
            }
        }
        if (found == null) {
            found = String.valueOf(last + 1);
            Files.createDirectories(folder(found).toPath());
        }
        write(playing, found);
        return found;
    }

    private String nameOf(String id) throws IOException {
        File file = new File(folder(id), NAME);
        String name = file.exists() ? clean(read(file)) : "";
        return !name.isEmpty() ? name : id.equals(FIRST) ? "My save" : "Save " + id;
    }

    /** The name itself, or with the first number that makes it one of its own. */
    private String unused(String name, int first) throws IOException {
        String base = name.isEmpty() ? "Save" : name;
        for (int number = first;; number++) {
            String one = number == 1 ? base : base + " " + number;
            boolean isUsed = false;
            for (Save save : list()) {
                isUsed |= save.name.equalsIgnoreCase(one);
            }
            if (!isUsed) {
                return one;
            }
        }
    }

    private static String clean(String name) {
        String clean = name.replaceAll("[\\p{Cntrl}]", " ").trim().replaceAll(" +", " ");
        return clean.codePointCount(0, clean.length()) <= MOST_LETTERS ? clean : clean.substring(0, clean.offsetByCodePoints(0, MOST_LETTERS)).trim();
    }

    private File empty(String name) throws IOException {
        Files.createDirectories(all.toPath());
        File folder = new File(all, name);
        Saves.delete(folder);
        return folder;
    }

    /**
     * Moves the profile folders, each in one step. Those that were moved before are no longer there to move. One that cannot be moved
     * takes those before it back.
     */
    private static void moveAll(File from, File to) throws IOException {
        Files.createDirectories(to.toPath());
        List<File> moved = new ArrayList<>();
        try {
            for (File folder : Saves.saveFolders(from)) {
                rename(folder, new File(to, folder.getName()));
                moved.add(folder);
            }
        } catch (IOException e) {
            for (File folder : moved) {
                new File(to, folder.getName()).renameTo(folder);
            }
            throw e;
        }
    }

    private static void rename(File from, File to) throws IOException {
        if (to.exists() || !from.renameTo(to)) {
            throw new IOException("could not move " + from + " to " + to);
        }
    }

    private static void copy(File from, File to) throws IOException {
        if (from.isDirectory()) {
            Files.createDirectories(to.toPath());
            File[] inside = from.listFiles();
            if (inside == null) {
                throw new IOException("could not read " + from);
            }
            for (File one : inside) {
                copy(one, new File(to, one.getName()));
            }
            return;
        }
        try (FileOutputStream out = new FileOutputStream(to)) {
            Files.copy(from.toPath(), out);
            out.getFD().sync();
        }
        to.setLastModified(from.lastModified());
    }

    private static String read(File file) throws IOException {
        return new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8).trim();
    }

    /** Beside it first and then in its place, so that a note is never half written. */
    private static void write(File file, String text) throws IOException {
        Files.createDirectories(file.getParentFile().toPath());
        File fresh = new File(file.getParentFile(), file.getName() + ".new");
        try (FileOutputStream out = new FileOutputStream(fresh)) {
            out.write(text.getBytes(StandardCharsets.UTF_8));
            out.getFD().sync();
        }
        Files.move(fresh.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING);
    }
}
