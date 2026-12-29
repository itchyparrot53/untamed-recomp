package com.untamed.recomp;

import java.io.RandomAccessFile;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;

/** Run by scripts/test-launcher.ps1 with the real image (only read) and a scratch folder. */
final class DiscTest {
    private static int failed;

    public static void main(String[] args) throws Exception {
        Path scratch = Paths.get(args[1]);
        try (FileChannel image = FileChannel.open(Paths.get(args[0]), StandardOpenOption.READ)) {
            long start = System.nanoTime();
            Disc disc = Disc.check(image, percent -> { });
            System.out.printf("real disc: %d files in %d ms%n", disc.fileCount(), (System.nanoTime() - start) / 1000000);
            byte[] picture = disc.wallpaper();
            expect("wallpaper found", picture != null);
            if (picture != null) {
                Files.write(scratch.resolve("wallpaper.png"), picture);
                java.awt.image.BufferedImage read = javax.imageio.ImageIO.read(new java.io.ByteArrayInputStream(picture));
                expect("wallpaper is 1120x770", read != null && read.getWidth() == 1120 && read.getHeight() == 770);
            }
            // The first 300 MB hold the file list, but not every file.
            Path cut = scratch.resolve("cut.iso");
            try (FileChannel out = FileChannel.open(cut, StandardOpenOption.CREATE, StandardOpenOption.WRITE,
                    StandardOpenOption.TRUNCATE_EXISTING)) {
                image.transferTo(0, 300L << 20, out);
            }
            expect(cut, Disc.Problem.CUT_SHORT);
            Files.delete(cut);
        }
        Path zip = scratch.resolve("game.zip");
        Files.write(zip, new byte[] {'P', 'K', 3, 4});
        expect(zip, Disc.Problem.NOT_A_DISC);
        Path empty = scratch.resolve("empty.iso");
        Files.write(empty, new byte[0]);
        expect(empty, Disc.Problem.NOT_A_DISC);
        expect(disc(scratch, "none.iso", "readme.txt", new byte[100]), Disc.Problem.OTHER_GAME);
        expect(disc(scratch, "other.iso", "default.xex", xex(0x11223344)), Disc.Problem.OTHER_GAME);
        expect(disc(scratch, "version.iso", "default.xex", xex(Disc.TITLE_ID)), Disc.Problem.OTHER_VERSION);
        search(Paths.get(args[0]), scratch);
        System.out.println(failed == 0 ? "PASS" : failed + " FAILED");
        System.exit(failed == 0 ? 0 : 1);
    }

    /** A tree of folders like that of a device. The real image is only linked into it. */
    private static void search(Path real, Path scratch) throws Exception {
        Path top = Files.createTempDirectory(scratch, "device");
        Path games = Files.createDirectories(top.resolve("Roms/xbox360"));
        Files.createLink(games.resolve("any name at all.ISO"), real);
        disc(games, "wrong release.iso", "default.xex", xex(Disc.TITLE_ID));
        disc(games, "other game.iso", "default.xex", xex(0x11223344));
        Files.write(games.resolve("broken.iso"), new byte[70000]);
        Files.write(games.resolve("Untamed.zip"), new byte[] {'P', 'K', 3, 4});
        for (String closed : new String[] {".trash", "Android/data"}) {
            disc(Files.createDirectories(top.resolve(closed)), "hidden.iso", "default.xex", xex(Disc.TITLE_ID));
        }
        disc(Files.createDirectories(top.resolve("Download/Android")), "deeper.iso", "default.xex", xex(Disc.TITLE_ID));
        java.util.TreeMap<String, Object> found = new java.util.TreeMap<>();
        for (DiscSearch.Found one : new DiscSearch().run(java.util.List.of(top.toFile(), top.resolve("no such card").toFile()), folders -> { })) {
            found.put(one.file.getName(), one.problem == null ? "right" : one.problem.problem);
        }
        expect("search finds the game under any name, and nothing else: " + found,
                found.toString().equals("{any name at all.ISO=right, deeper.iso=OTHER_VERSION, wrong release.iso=OTHER_VERSION}"));
        DiscSearch stopped = new DiscSearch();
        stopped.stop();
        expect("a stopped search ends", stopped.run(java.util.List.of(top.toFile()), folders -> { }).isEmpty());
        try (java.util.stream.Stream<Path> all = Files.walk(top)) {
            for (Path path : all.sorted(java.util.Comparator.reverseOrder()).toArray(Path[]::new)) {
                Files.delete(path);
            }
        }
        expect("the real image is still there", Files.size(real) > 7L << 30);
    }

    private static byte[] xex(int title) {
        java.nio.ByteBuffer data = java.nio.ByteBuffer.allocate(64);
        data.putInt(0, 0x58455832).putInt(20, 1).putInt(24, 0x40006).putInt(28, 40).putInt(52, title);
        return data.array();
    }

    /** A small image with one file. */
    private static Path disc(Path folder, String name, String file, byte[] content) throws Exception {
        java.nio.ByteBuffer data = java.nio.ByteBuffer.allocate(36 * 2048).order(java.nio.ByteOrder.LITTLE_ENDIAN);
        byte[] magic = "MICROSOFT*XBOX*MEDIA".getBytes("US-ASCII");
        for (int i = 0; i < magic.length; i++) {
            data.put(32 * 2048 + i, magic[i]);
        }
        data.putInt(32 * 2048 + 20, 33).putInt(32 * 2048 + 24, 2048);
        int at = 33 * 2048;
        data.putInt(at + 4, 34).putInt(at + 8, content.length).put(at + 13, (byte) file.length());
        for (int i = 0; i < file.length(); i++) {
            data.put(at + 14 + i, (byte) file.charAt(i));
        }
        for (int i = 0; i < content.length; i++) {
            data.put(34 * 2048 + i, content[i]);
        }
        Path path = folder.resolve(name);
        Files.write(path, data.array());
        return path;
    }

    private static void expect(Path file, Disc.Problem problem) throws Exception {
        try (RandomAccessFile open = new RandomAccessFile(file.toFile(), "r")) {
            Disc.check(open.getChannel(), percent -> { });
            expect(file.getFileName() + " refused as " + problem, false);
        } catch (Disc.DiscException e) {
            expect(file.getFileName() + " refused as " + problem + " (" + e.getMessage() + ")", e.problem == problem);
        }
    }

    private static void expect(String what, boolean good) {
        System.out.println((good ? "ok     " : "FAILED ") + what);
        failed += good ? 0 : 1;
    }
}
