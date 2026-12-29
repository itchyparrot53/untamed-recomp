package com.untamed.recomp;

import java.io.File;
import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.IntConsumer;

/**
 * Looks through folders for images of the game. It goes by what is in a file, not by its name, and only reads.
 *
 * No Android classes here, so that android/tests can run it on a PC.
 */
final class DiscSearch {
    /** An image of the game. {@link #problem} is null when it is whole and the right release. */
    static final class Found {
        final File file;
        final Disc.DiscException problem;

        Found(File file, Disc.DiscException problem) {
            this.file = file;
            this.problem = problem;
        }
    }

    private volatile boolean isStopped;

    void stop() {
        isStopped = true;
    }

    boolean isStopped() {
        return isStopped;
    }

    /** All images of the game under these folders. Tells now and then how many folders it has seen. */
    List<Found> run(List<File> roots, IntConsumer progress) {
        List<Found> found = new ArrayList<>();
        int[] folders = {0};
        for (File root : roots) {
            Path top = root.toPath();
            try {
                Files.walkFileTree(top, new SimpleFileVisitor<Path>() {
                    @Override
                    public FileVisitResult preVisitDirectory(Path folder, BasicFileAttributes about) {
                        if (isStopped) {
                            return FileVisitResult.TERMINATE;
                        }
                        // Other apps' own folders are closed to us, and hidden ones hold trash and caches.
                        if (!folder.equals(top) && (isHidden(folder) || folder.equals(top.resolve("Android")))) {
                            return FileVisitResult.SKIP_SUBTREE;
                        }
                        if (++folders[0] % 20 == 0) {
                            progress.accept(folders[0]);
                        }
                        return FileVisitResult.CONTINUE;
                    }

                    @Override
                    public FileVisitResult visitFile(Path file, BasicFileAttributes about) {
                        if (about.isRegularFile() && !isHidden(file) && file.toString().toLowerCase(Locale.ROOT).endsWith("iso")) {
                            look(file, found);
                        }
                        return isStopped ? FileVisitResult.TERMINATE : FileVisitResult.CONTINUE;
                    }

                    @Override
                    public FileVisitResult visitFileFailed(Path file, IOException e) {
                        return FileVisitResult.CONTINUE;
                    }

                    @Override
                    public FileVisitResult postVisitDirectory(Path folder, IOException e) {
                        return FileVisitResult.CONTINUE;
                    }
                });
            } catch (IOException | SecurityException e) {
                // A card that was just taken out. The others still count.
                continue;
            }
        }
        return found;
    }

    private static boolean isHidden(Path path) {
        return path.getFileName().toString().startsWith(".");
    }

    private static void look(Path file, List<Found> found) {
        try (FileChannel image = FileChannel.open(file, StandardOpenOption.READ)) {
            if (!Disc.isThisGame(image)) {
                return;
            }
            Disc.DiscException problem = null;
            try {
                Disc.check(image, percent -> { });
            } catch (Disc.DiscException e) {
                problem = e;
            }
            found.add(new Found(file.toFile(), problem));
        } catch (IOException | RuntimeException e) {
            // Another game, no disc at all, or not readable: none of them is worth a word here.
        }
    }
}
