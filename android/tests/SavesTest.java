package com.untamed.recomp;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.Arrays;
import java.util.TreeMap;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/** SavesTest REAL-USER-FOLDER SCRATCH: works on copies of a real save, which it only reads. */
final class SavesTest {
    private static final String GAME = "B13EBABEBABEBABE/545107DE/00000001/";
    private static final String DOWNLOADED = "0000000000000000/545107DE/00000002/A/";
    private static final String NOTE = "untamed-backup.txt";
    private static final String GOOD = "Untamed Recompiled save backup 1\nfiles 1\n";
    private static final String TWO = GOOD.replace("files 1", "files 2");
    private static int failed;

    public static void main(String[] args) throws Exception {
        Path scratch = Files.createTempDirectory(Files.createDirectories(Paths.get(args[1])), "run");
        Path here = scratch.resolve("here/user");
        copy(Paths.get(args[0]), here);
        Files.createDirectories(here.resolve("cache/shaders"));
        Files.write(here.resolve("cache/shaders/x"), new byte[] {1, 2, 3});
        Files.write(here.resolve("console_history.txt"), new byte[] {4});
        Files.createDirectories(here.resolve("545107DE/profile/User"));
        Files.write(here.resolve("545107DE/profile/User/63E83FFF"), new byte[] {5});
        Files.createDirectories(here.resolve(DOWNLOADED));
        Files.write(here.resolve(DOWNLOADED + "content"), new byte[] {6});
        Saves saves = new Saves(here.toFile());
        TreeMap<String, String> original = list(here);
        long saved = saves.lastSaved();
        check("finds the save", saves.exist() && saved > 0);
        check("nothing to undo at first", !saves.canUndo());

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        saves.pack(out, "test");
        byte[] backup = out.toByteArray();
        saves.check(new ByteArrayInputStream(backup));
        Files.write(Paths.get(args[1]).resolve("backup.zip"), backup);
        System.out.println("     backup of " + backup.length + " bytes");

        // To an empty device.
        Path there = scratch.resolve("there/user");
        Files.createDirectories(there);
        Saves other = new Saves(there.toFile());
        check("no save on a new device", !other.exist());
        fails("no backup without a save", () -> other.pack(new ByteArrayOutputStream(), ""));
        long told = other.read(new ByteArrayInputStream(backup));
        check("tells when it was saved", Math.abs(told - saved) <= 2000);
        check("reading changes nothing", list(there).isEmpty());
        other.restore();
        check("the same files on a new device", list(there).equals(saveOnly(original)));
        check("nothing to undo there", !other.canUndo());

        // Over a newer save, then back and forth.
        Path game = here.resolve(GAME);
        Path file;
        try (Stream<Path> all = Files.walk(game)) {
            file = all.filter(p -> Files.isRegularFile(p) && !p.getFileName().toString().startsWith("__")).findFirst().get();
        }
        Files.write(file, new byte[] {9, 9, 9});
        Files.createDirectories(game.resolve("SECOND"));
        Files.write(game.resolve("SECOND/second"), new byte[] {7});
        TreeMap<String, String> newer = list(here);
        saves.read(new ByteArrayInputStream(backup));
        check("reading leaves the newer save", list(here).equals(newer));
        saves.restore();
        check("restored, cache as it was", list(here).equals(original));
        check("can be undone", saves.canUndo());
        saves.undo();
        check("undone", list(here).equals(newer));
        saves.undo();
        check("undone twice", list(here).equals(original));

        // Files that must be refused, each without a change.
        refuse(saves, here, "empty file", new byte[0]);
        refuse(saves, here, "not a zip", "hello, this is no zip".getBytes(StandardCharsets.UTF_8));
        refuse(saves, here, "another zip", zip("readme.txt", "x"));
        refuse(saves, here, "no save in it", zip(NOTE, GOOD, "achievements/545107DE.toml", "x"));
        refuse(saves, here, "path upwards", zip(NOTE, TWO, GAME + "A/a", "x", "achievements/../../../evil", "x"));
        refuse(saves, here, "path from the root", zip(NOTE, TWO, GAME + "A/a", "x", "/evil", "x"));
        refuse(saves, here, "path with backslashes", zip(NOTE, TWO, GAME + "A/a", "x", "achievements/..\\..\\evil", "x"));
        refuse(saves, here, "another game", zip(NOTE, GOOD, GAME.replace("545107DE", "41560817") + "A/a", "x"));
        refuse(saves, here, "downloaded content", zip(NOTE, TWO, GAME + "A/a", "x", DOWNLOADED + "x", "x"));
        refuse(saves, here, "something for the cache", zip(NOTE, TWO, GAME + "A/a", "x", "cache/shaders/x", "x"));
        refuse(saves, here, "a file twice as folder", zip(NOTE, TWO, GAME + "A/a", "x", GAME + "A/a/b", "x"));
        refuse(saves, here, "far too large", zip(NOTE, GOOD, GAME + "A/a", new String(new char[130 << 20])));
        refuse(saves, here, "cut between two files", zip(NOTE, TWO, GAME + "A/a", "x"));
        byte[] changed = backup.clone();
        changed[backup.length / 2] ^= 0x55;
        refuse(saves, here, "one byte changed", changed);
        for (int part = 1; part < 10; part++) {
            // The last tenth may be only the list at the end, which a stream does not need. Whole files or a refusal are both right.
            refuse(saves, here, "cut at " + part + "/10", Arrays.copyOf(backup, backup.length * part / 10));
        }
        try (Stream<Path> all = Files.walk(scratch)) {
            check("nothing written elsewhere", all.noneMatch(p -> p.getFileName().toString().contains("evil")));
        }

        // Time of play.
        File played = scratch.resolve("played").toFile();
        ZoneId zone = ZoneId.of("Europe/Berlin");
        long now = ZonedDateTime.of(2026, 3, 1, 0, 20, 0, 0, zone).toInstant().toEpochMilli();
        check("never played", !new Played(played).isKnown());
        new Played(played).add(30, now, false);
        check("a crash is remembered", new Played(played).isKnown() && !new Played(played).isEnded() && new Played(played).length().equals("less than a minute"));
        new Played(played).add(3600 * 3 + 20 * 60, now, true);
        check("time adds up", new Played(played).length().equals("3 h 20 min") && new Played(played).isEnded());
        check("today", new Played(played).when(now + 60000, zone).equals("today at 0:20"));
        check("yesterday, by the calendar", Played.day(now - 30 * 60000, now, zone).equals("yesterday at 23:50"));
        check("a date", Played.day(now - 86400000L * 20, now, zone).equals("on 9 February"));
        check("a date of last year", Played.day(now - 86400000L * 100, now, zone).equals("on 21 November 2025"));
        Files.write(played.toPath(), "rubbish".getBytes(StandardCharsets.UTF_8));
        check("rubbish is no trouble", !new Played(played).isKnown());

        System.out.println(failed == 0 ? "PASS" : failed + " FAILED");
        System.exit(failed == 0 ? 0 : 1);
    }

    private interface Try {
        void run() throws IOException;
    }

    private static void fails(String what, Try what2) throws IOException {
        try {
            what2.run();
            check(what, false);
        } catch (Saves.Problem e) {
            check(what + " (" + e.getMessage() + ")", true);
        }
    }

    private static void refuse(Saves saves, Path here, String what, byte[] file) throws IOException {
        TreeMap<String, String> was = list(here);
        fails(what, () -> saves.read(new ByteArrayInputStream(file)));
        check("  and nothing changed", list(here).equals(was) && !Files.exists(here.resolveSibling("user-new")));
    }

    private static byte[] zip(String... parts) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(out)) {
            for (int i = 0; i < parts.length; i += 2) {
                zip.putNextEntry(new ZipEntry(parts[i]));
                zip.write(parts[i + 1].getBytes(StandardCharsets.UTF_8));
                zip.closeEntry();
            }
        }
        return out.toByteArray();
    }

    private static TreeMap<String, String> saveOnly(TreeMap<String, String> all) {
        TreeMap<String, String> some = new TreeMap<>(all);
        some.keySet().removeIf(name -> name.startsWith("cache") || name.startsWith(DOWNLOADED) || name.startsWith("console"));
        return some;
    }

    private static TreeMap<String, String> list(Path folder) throws IOException {
        TreeMap<String, String> list = new TreeMap<>();
        try (Stream<Path> all = Files.walk(folder)) {
            for (Path file : (Iterable<Path>) all.filter(Files::isRegularFile)::iterator) {
                list.put(folder.relativize(file).toString().replace('\\', '/'), Arrays.hashCode(Files.readAllBytes(file)) + " " + Files.size(file));
            }
        }
        return list;
    }

    private static void copy(Path from, Path to) throws IOException {
        try (Stream<Path> all = Files.walk(from)) {
            for (Path file : (Iterable<Path>) all::iterator) {
                String name = from.relativize(file).toString().replace('\\', '/');
                if (name.startsWith("cache")) {
                    continue;
                }
                if (Files.isDirectory(file)) {
                    Files.createDirectories(to.resolve(name));
                } else {
                    Files.copy(file, to.resolve(name), java.nio.file.StandardCopyOption.COPY_ATTRIBUTES);
                }
            }
        }
    }

    private static void check(String what, boolean isRight) {
        System.out.println((isRight ? "ok   " : "WRONG ") + what);
        failed += isRight ? 0 : 1;
    }
}
