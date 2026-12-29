package com.untamed.recomp;

import java.io.ByteArrayOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Reads the player's Xbox 360 disc image. It never writes to it.
 *
 * No Android classes here, so that android/tests can run it on a PC.
 */
final class Disc {
    /** The title ID of MX vs. ATV Untamed. */
    static final int TITLE_ID = 0x545107DE;
    /** SHA-256 of the default.xex that the game code in this app was made from. */
    static final String XEX_SHA256 = "966cfb0ca25816b10f639db7695b1bf98d95434faab95c0c2c56ead4dc279327";

    enum Problem { NOT_A_DISC, OTHER_GAME, OTHER_VERSION, CUT_SHORT, DAMAGED }

    /** What is wrong with the image. {@link #needed} is the size it should have at least, or 0. */
    static final class DiscException extends IOException {
        final Problem problem;
        final long needed;

        DiscException(Problem problem, String detail, long needed) {
            super(detail);
            this.problem = problem;
            this.needed = needed;
        }
    }

    interface Progress {
        /** Percent from 0 to 100. */
        void at(int percent);
    }

    private static final class Entry {
        final String path;
        final long offset;
        final long length;

        Entry(String path, long offset, long length) {
            this.path = path;
            this.offset = offset;
            this.length = length;
        }
    }

    private static final int SECTOR = 2048;
    private static final long[] GAME_OFFSETS = {0, 0xFB20, 0x20600, 0x2080000, 0xFD90000};
    private static final byte[] MAGIC = "MICROSOFT*XBOX*MEDIA".getBytes(StandardCharsets.US_ASCII);
    private static final int MAX_TABLE = 32 << 20;
    private static final int MAX_ENTRIES = 200000;
    private static final int DIRECTORY = 0x10;

    private final FileChannel image;
    private final long size;
    private final List<Entry> files = new ArrayList<>();

    private Disc(FileChannel image) throws IOException {
        this.image = image;
        this.size = image.size();
    }

    /** Checks the whole image, except for the content of the big files. Returns it when it is the right disc. */
    static Disc check(FileChannel image, Progress progress) throws IOException {
        Disc disc = new Disc(image);
        progress.at(5);
        disc.readFileList();
        progress.at(40);
        Entry xex = disc.find("default.xex");
        if (xex == null) {
            throw new DiscException(Problem.OTHER_GAME, "no default.xex", 0);
        }
        // The files stand in any order: the last byte that one of them needs is what a whole image has.
        long needed = 0;
        for (Entry file : disc.files) {
            needed = Math.max(needed, file.offset + file.length);
        }
        if (needed > disc.size) {
            throw new DiscException(Problem.CUT_SHORT, "needs " + needed + " bytes, has " + disc.size, needed);
        }
        byte[] program = disc.read(xex.offset, xex.length, 64 << 20);
        progress.at(70);
        int title = titleId(program);
        if (title != TITLE_ID) {
            throw new DiscException(Problem.OTHER_GAME, String.format(Locale.ROOT, "title %08X", title), 0);
        }
        String hash = sha256(program);
        if (!hash.equals(XEX_SHA256)) {
            throw new DiscException(Problem.OTHER_VERSION, "default.xex " + hash, 0);
        }
        progress.at(100);
        return disc;
    }

    /** Whether an image is this game, in whatever state. Reads very little, as a search asks this of every image. */
    static boolean isThisGame(FileChannel image) throws IOException {
        Entry xex = open(image).find("default.xex");
        return xex != null && xex.length <= Integer.MAX_VALUE && xex.length > 0
                && titleId(new Disc(image).read(xex.offset, Math.min(xex.length, 64 << 10), 64 << 10)) == TITLE_ID;
    }

    /** Reads only the list of files, of an image that was checked before. */
    static Disc open(FileChannel image) throws IOException {
        Disc disc = new Disc(image);
        disc.readFileList();
        return disc;
    }

    /** The game's program, the one that the recompiler's settings are for. */
    byte[] program() throws IOException {
        Entry xex = find("default.xex");
        byte[] program = xex == null ? new byte[0] : read(xex.offset, xex.length, 64 << 20);
        if (!sha256(program).equals(XEX_SHA256)) {
            throw new DiscException(Problem.OTHER_VERSION, "default.xex", 0);
        }
        return program;
    }

    int fileCount() {
        return files.size();
    }

    private Entry find(String path) {
        for (Entry file : files) {
            if (file.path.equalsIgnoreCase(path)) {
                return file;
            }
        }
        return null;
    }

    private void readFileList() throws IOException {
        long game = -1;
        for (long offset : GAME_OFFSETS) {
            long at = offset + 32L * SECTOR;
            if (at + MAGIC.length <= size && java.util.Arrays.equals(read(at, MAGIC.length, MAGIC.length), MAGIC)) {
                game = offset;
                break;
            }
        }
        if (game < 0) {
            throw new DiscException(Problem.NOT_A_DISC, "no Xbox 360 file system", 0);
        }
        ByteBuffer volume = wrap(read(game + 32L * SECTOR + MAGIC.length, 8, 8));
        ArrayDeque<Entry> folders = new ArrayDeque<>();
        folders.add(new Entry("", game + sector(volume, 0) * SECTOR, unsigned(volume, 4)));
        int count = 0;
        while (!folders.isEmpty()) {
            Entry folder = folders.poll();
            if (folder.length == 0) {
                continue;
            }
            ByteBuffer table = wrap(read(folder.offset, folder.length, MAX_TABLE));
            ArrayDeque<Integer> open = new ArrayDeque<>();
            Set<Integer> seen = new HashSet<>();
            open.add(0);
            while (!open.isEmpty()) {
                int at = open.poll();
                if (!seen.add(at) || ++count > MAX_ENTRIES) {
                    throw new DiscException(Problem.DAMAGED, "file list repeats", 0);
                }
                if (at + 14 > table.limit() || at + 14 + (table.get(at + 13) & 0xFF) > table.limit()) {
                    throw new DiscException(Problem.DAMAGED, "file list ends early", 0);
                }
                int left = table.getShort(at) & 0xFFFF;
                int right = table.getShort(at + 2) & 0xFFFF;
                // An empty part of the table is filled with FF.
                if (left == 0xFFFF && right == 0xFFFF) {
                    continue;
                }
                if (left != 0) {
                    open.add(left * 4);
                }
                if (right != 0) {
                    open.add(right * 4);
                }
                byte[] name = new byte[table.get(at + 13) & 0xFF];
                for (int i = 0; i < name.length; i++) {
                    name[i] = table.get(at + 14 + i);
                }
                String path = folder.path + new String(name, StandardCharsets.ISO_8859_1);
                long offset = game + sector(table, at + 4) * SECTOR;
                long length = unsigned(table, at + 8);
                if ((table.get(at + 12) & DIRECTORY) != 0) {
                    folders.add(new Entry(path + "/", offset, length));
                } else {
                    files.add(new Entry(path, offset, length));
                }
            }
        }
    }

    /** The title ID that the program names in its execution info. */
    static int titleId(byte[] xex) {
        ByteBuffer data = ByteBuffer.wrap(xex);
        if (xex.length < 24 || data.getInt(0) != 0x58455832) {
            return 0;
        }
        int count = data.getInt(20);
        for (int i = 0; i < count && 24 + i * 8 + 8 <= xex.length; i++) {
            if (data.getInt(24 + i * 8) == 0x40006) {
                int at = data.getInt(24 + i * 8 + 4);
                return at >= 0 && at + 16 <= xex.length ? data.getInt(at + 12) : 0;
            }
        }
        return 0;
    }

    /**
     * The wallpaper in the console theme that is on the disc, as a PNG file, or null.
     *
     * The theme is a console package. Its blocks of checksums stand between the blocks of the
     * picture, two before every 170 blocks and two more before the second group.
     */
    byte[] wallpaper() throws IOException {
        Entry theme = find("MX07DashboardTheme");
        if (theme == null || theme.length > 16 << 20) {
            return null;
        }
        byte[] data = read(theme.offset, theme.length, 16 << 20);
        for (int at = 0xC000; at + 24 < data.length; at += 0x1000) {
            ByteBuffer head = ByteBuffer.wrap(data, at, 24);
            if (head.getLong() == 0x89504E470D0A1A0AL && head.getInt(at + 16) >= 1000) {
                return png(data, at);
            }
        }
        return null;
    }

    private static byte[] png(byte[] data, int start) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (int at = start; at + 0x1000 <= data.length; at += 0x1000) {
            boolean checksums = at >= 0xB7000 && at < 0xBB000
                    || at >= 0x165000 && (at - 0x165000) % 0xAC000 < 0x2000;
            if (!checksums) {
                out.write(data, at, 0x1000);
            }
        }
        byte[] joined = out.toByteArray();
        ByteBuffer chunks = ByteBuffer.wrap(joined);
        int at = 8;
        while (at + 12 <= joined.length) {
            int length = chunks.getInt(at);
            if (length < 0 || length > joined.length - at - 12) {
                return null;
            }
            boolean last = chunks.getInt(at + 4) == 0x49454E44;
            at += 12 + length;
            if (last) {
                return java.util.Arrays.copyOf(joined, at);
            }
        }
        return null;
    }

    private byte[] read(long offset, long length, int limit) throws IOException {
        if (length < 0 || length > limit) {
            throw new DiscException(Problem.DAMAGED, "a part is too large", 0);
        }
        if (offset < 0 || offset + length > size) {
            throw new DiscException(Problem.CUT_SHORT, "ends early", offset + length);
        }
        ByteBuffer buffer = ByteBuffer.allocate((int) length);
        while (buffer.hasRemaining()) {
            if (image.read(buffer, offset + buffer.position()) < 0) {
                throw new EOFException();
            }
        }
        return buffer.array();
    }

    private static ByteBuffer wrap(byte[] data) {
        return ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN);
    }

    private static long sector(ByteBuffer data, int at) {
        return unsigned(data, at);
    }

    private static long unsigned(ByteBuffer data, int at) {
        return data.getInt(at) & 0xFFFFFFFFL;
    }

    private static String sha256(byte[] data) {
        try {
            StringBuilder text = new StringBuilder();
            for (byte b : MessageDigest.getInstance("SHA-256").digest(data)) {
                text.append(String.format(Locale.ROOT, "%02x", b));
            }
            return text.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
