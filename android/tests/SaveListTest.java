package com.untamed.recomp;

import java.io.BufferedInputStream;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeMap;
import java.util.stream.Stream;

/** SaveListTest SCRATCH: several saves, switches that are cut off at every point, and backups of all. */
final class SaveListTest {
    private static final String PROFILE = "B13EBABEBABEBABE";
    private static final String FILE = PROFILE + "/545107DE/00000001/NFS SHIFT/NFS SHIFT";
    private static int failed;

    public static void main(String[] args) throws Exception {
        Path scratch = Files.createTempDirectory(Files.createDirectories(Paths.get(args[0])), "list");
        Path user = scratch.resolve("a/user");
        put(user, "first");
        Files.createDirectories(user.resolve("cache"));
        Files.write(user.resolve("cache/x"), new byte[] {1});
        SaveList list = new SaveList(user.toFile());

        // The save from before there was a list.
        check("the save that was there is the first one", names(list).equals("My save*") && list.playing().id.equals("1") && word(user).equals("first"));
        check("the player's files were not moved", new File(user.toFile(), FILE).exists() && Files.exists(user.resolve("cache/x")));

        SaveList.Save copy = list.copy("1");
        check("a copy is called Copy 2", copy.name.equals("Copy 2") && names(list).equals("My save*, Copy 2"));
        check("a copy has the same files", read(copy.folder.toPath()).equals(read(user)));
        check("a copy has the same time", new Saves(copy.folder).lastSaved() == new Saves(user.toFile()).lastSaved());
        check("the next copy is Copy 3", list.copy(copy.id).name.equals("Copy 3"));
        put(user, "first, played on");
        check("playing on leaves the copy alone", word(copy.folder.toPath()).equals("first"));

        // A new career, and back.
        SaveList.Save fresh = list.create();
        check("a new career has no save yet", !new Saves(fresh.folder).exist() && fresh.name.equals("New save"));
        fails("there is nothing to copy in it", () -> list.copy(fresh.id));
        list.play(fresh.id);
        check("the game finds nothing to load", !new Saves(user.toFile()).exist() && list.playing().id.equals(fresh.id));
        check("the cache stays", Files.exists(user.resolve("cache/x")));
        put(user, "second career");
        list.play("1");
        check("the first career is back", word(user).equals("first, played on") && names(list).equals("My save*, Copy 2, Copy 3, New save"));
        list.play(fresh.id);
        check("and the second", word(user).equals("second career"));
        list.play(fresh.id);
        check("playing the same one changes nothing", word(user).equals("second career"));

        // Names.
        list.rename(copy.id, "  Cheats \n and fun ");
        check("a new name, tidied", names(list).equals("My save, Cheats and fun, Copy 3, New save*"));
        fails("no empty name", () -> list.rename(copy.id, "  "));
        fails("no name twice", () -> list.rename(copy.id, "copy 3"));
        list.rename(copy.id, "cheats and FUN");
        check("its own name in other letters is fine", names(list).contains("cheats and FUN"));
        list.rename(copy.id, "x".repeat(28) + "\uD83C\uDFCE\uD83C\uDFCE\uD83C\uDFCE");
        check("a long name is cut between letters", list.list().get(1).name.equals("x".repeat(28) + "\uD83C\uDFCE\uD83C\uDFCE"));
        check("the next free copy name", list.copy("1").name.equals("Copy 2"));

        // Deleting.
        fails("the one being played cannot be deleted", () -> list.delete(fresh.id));
        list.delete(copy.id);
        check("a deleted one is gone", list.list().size() == 4 && !scratch.resolve("a/saves/" + copy.id).toFile().exists());
        fails("nor can it be played", () -> list.play(copy.id));
        check("the others are as they were", word(user).equals("second career"));

        // Undo of a restore belongs to a save.
        ByteArrayOutputStream one = new ByteArrayOutputStream();
        list.play("1");
        list.files(list.playing()).pack(one, "test");
        put(user, "newer");
        Saves files = list.files(list.playing());
        files.read(new ByteArrayInputStream(one.toByteArray()));
        files.restore();
        check("restored, and can be undone", word(user).equals("first, played on") && files.canUndo());
        list.play(fresh.id);
        check("another save has nothing to undo", !list.files(list.playing()).canUndo());
        files = list.files(list.playing());
        files.read(new ByteArrayInputStream(one.toByteArray()));
        files.restore();
        check("restored over the second career", word(user).equals("first, played on") && files.canUndo());
        files.undo();
        check("and undone", word(user).equals("second career"));
        list.play("1");
        list.files(list.playing()).undo();
        check("the first one's undo is still its own", word(user).equals("newer"));

        // A backup as a save of its own.
        files = list.files(list.playing());
        files.read(new ByteArrayInputStream(one.toByteArray()));
        SaveList.Save added = list.adopt(files.fresh(), "Backup");
        check("a backup can be added beside the others", added.name.equals("Backup") && word(added.folder.toPath()).equals("first, played on") && word(user).equals("newer"));

        // Backups of all.
        ByteArrayOutputStream every = new ByteArrayOutputStream();
        int count = list.packAll(every, "test");
        Saves.check(new ByteArrayInputStream(every.toByteArray()), count);
        check("knows a backup of all", SaveList.isOfAll(stream(every)) && !SaveList.isOfAll(stream(one)));
        BufferedInputStream kept = stream(one);
        SaveList.isOfAll(kept);
        check("looking leaves the file whole", java.util.Arrays.equals(kept.readAllBytes(), one.toByteArray()));
        check("a file that is no zip is none", !SaveList.isOfAll(new BufferedInputStream(new ByteArrayInputStream(new byte[10]))));
        Path other = scratch.resolve("b/user");
        put(other, "someone's own");
        SaveList there = new SaveList(other.toFile());
        there.addAll(new ByteArrayInputStream(every.toByteArray()));
        check("all of them on another device, beside the one there", there.list().size() == 1 + list.list().size() && word(other).equals("someone's own"));
        check("a name that is there gets a number", names(there).startsWith("My save*, My save 2,"));
        int before = there.list().size();
        byte[] cut = java.util.Arrays.copyOf(every.toByteArray(), every.size() / 2);
        fails("half a backup adds nothing", () -> there.addAll(new ByteArrayInputStream(cut)));
        check("and leaves the list as it was", there.list().size() == before);
        fails("an old backup is not one of all", () -> there.addAll(new ByteArrayInputStream(one.toByteArray())));
        fails("a backup of all is not one save", () -> there.files(there.playing()).read(new ByteArrayInputStream(every.toByteArray())));

        // A lost note of which one is played.
        Files.delete(scratch.resolve("a/saves/playing.txt"));
        check("finds out which one is played", new SaveList(user.toFile()).playing().id.equals("1") && word(user).equals("newer"));

        cutOff(scratch);
        blocked(scratch);
        System.out.println(failed == 0 ? "PASS" : failed + " FAILED");
        System.exit(failed == 0 ? 0 : 1);
    }

    /** Every state that a switch can be left in: each step done or not, with several folders to move. */
    private static void cutOff(Path scratch) throws Exception {
        String[] folders = {PROFILE, "545107DE", "achievements"};
        boolean all = true;
        for (String stage : new String[] {"away", "in", "back"}) {
            for (int moved = 0; moved <= folders.length; moved++) {
                Path user = scratch.resolve("cut-" + stage + moved + "/user");
                SaveList list = new SaveList(user.toFile());
                fill(user, "one");
                String two = list.create().id;
                list.play(two);
                fill(user, "two");
                list.play("1");
                Path one = user.resolveSibling("saves/1/data");
                Path other = user.resolveSibling("saves/" + two + "/data");
                Files.createDirectories(one);
                for (int i = 0; i < folders.length; i++) {
                    boolean isAway = !stage.equals("away") || i < moved;
                    if (stage.equals("back")) {
                        isAway = i >= moved;
                    }
                    if (isAway) {
                        Files.move(user.resolve(folders[i]), one.resolve(folders[i]));
                    }
                    if (stage.equals("in") && i < moved) {
                        Files.move(other.resolve(folders[i]), user.resolve(folders[i]));
                    }
                }
                Files.write(user.resolveSibling("saves/change.txt"), (stage + " 1 " + two).getBytes(StandardCharsets.UTF_8));
                SaveList again = new SaveList(user.toFile());
                String now = again.playing().id;
                boolean isBack = stage.equals("back");
                all &= now.equals(isBack ? "1" : two) && isAll(user, isBack ? "one" : "two") && isAll(isBack ? other : one, isBack ? "two" : "one")
                        && !Files.exists(user.resolveSibling("saves/change.txt")) && !Files.exists(isBack ? one : other);
                again.play(isBack ? two : "1");
                all &= isAll(user, isBack ? "two" : "one");
            }
        }
        check("a switch that was cut off anywhere is finished, and loses nothing", all);
    }

    /** Folders that cannot be moved: a file that is open cannot be on Windows. Everything goes back. */
    private static void blocked(Path scratch) throws Exception {
        Path user = scratch.resolve("blocked/user");
        SaveList list = new SaveList(user.toFile());
        fill(user, "one");
        String two = list.create().id;
        list.play(two);
        fill(user, "two");
        list.play("1");
        Path other = user.resolveSibling("saves/" + two + "/data");
        for (Path held : new Path[] {user.resolve(FILE), user.resolve("545107DE/profile/p"), user.resolve("achievements/a"), other.resolve(FILE),
                other.resolve("545107DE/profile/p"), other.resolve("achievements/a")}) {
            try (java.io.FileInputStream open = new java.io.FileInputStream(held.toFile())) {
                fails("a switch that cannot be done says so: " + user.getParent().relativize(held), () -> list.play(two));
            }
            check("  and both saves are whole", list.playing().id.equals("1") && isAll(user, "one") && isAll(other, "two")
                    && !Files.exists(user.resolveSibling("saves/change.txt")));
        }
        // Something that is already where the first save would go is kept.
        Path inTheWay = user.resolveSibling("saves/1/data/achievements");
        Files.createDirectories(inTheWay);
        Files.write(inTheWay.resolve("a"), new byte[] {3});
        list.play(two);
        check("something in the way is set aside", isAll(user, "two") && Files.exists(user.resolveSibling("saves/1/left-1/achievements/a")));
        list.play("1");
        check("and the first save comes back", isAll(user, "one"));
    }

    private static void fill(Path folder, String word) throws IOException {
        put(folder, word);
        Files.createDirectories(folder.resolve("545107DE/profile"));
        Files.write(folder.resolve("545107DE/profile/p"), word.getBytes(StandardCharsets.UTF_8));
        Files.createDirectories(folder.resolve("achievements"));
        Files.write(folder.resolve("achievements/a"), word.getBytes(StandardCharsets.UTF_8));
    }

    private static boolean isAll(Path folder, String word) throws IOException {
        TreeMap<String, String> files = read(folder);
        return files.size() == 3 && files.values().stream().allMatch(word::equals);
    }

    private static void put(Path folder, String word) throws IOException {
        Files.createDirectories(folder.resolve(FILE).getParent());
        Files.write(folder.resolve(FILE), word.getBytes(StandardCharsets.UTF_8));
    }

    private static String word(Path folder) throws IOException {
        return new String(Files.readAllBytes(folder.resolve(FILE)), StandardCharsets.UTF_8);
    }

    private static TreeMap<String, String> read(Path folder) throws IOException {
        TreeMap<String, String> files = new TreeMap<>();
        try (Stream<Path> all = Files.walk(folder)) {
            List<Path> list = new ArrayList<>(all.filter(Files::isRegularFile).filter(one -> !one.toString().contains("cache")).toList());
            for (Path one : list) {
                files.put(folder.relativize(one).toString(), new String(Files.readAllBytes(one), StandardCharsets.UTF_8));
            }
        }
        return files;
    }

    private static String names(SaveList list) throws IOException {
        List<String> names = new ArrayList<>();
        for (SaveList.Save save : list.list()) {
            names.add(save.name + (save.isPlaying ? "*" : ""));
        }
        return String.join(", ", names);
    }

    private static BufferedInputStream stream(ByteArrayOutputStream bytes) {
        return new BufferedInputStream(new ByteArrayInputStream(bytes.toByteArray()));
    }

    private interface Action {
        void run() throws IOException;
    }

    private static void fails(String what, Action action) {
        try {
            action.run();
            check(what, false);
        } catch (IOException e) {
            check(what, true);
        }
    }

    private static void check(String what, boolean ok) {
        System.out.println((ok ? "ok   " : "FAIL ") + what);
        if (!ok) {
            failed++;
        }
    }
}
