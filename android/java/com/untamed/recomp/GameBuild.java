package com.untamed.recomp;

import android.app.ActivityManager;
import android.content.Context;
import android.os.ParcelFileDescriptor;
import android.os.PowerManager;
import android.os.SystemClock;
import android.util.Log;
import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.FileWriter;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Makes the game's code on this device. The app holds none of it: the recompiler (librexglue.so) turns the program on
 * the player's disc into C++, and the compiler (libllvm.so, clang and lld in one) turns that into a library for this
 * processor. Both are programs that only bear a library's name, because Android lets an app run nothing else.
 *
 * What is done stays on the storage, so a build that was stopped goes on where it was.
 */
final class GameBuild {
    /** What a player can be told went wrong. */
    static final class Problem extends IOException {
        Problem(String message) {
            super(message);
        }
    }

    /** Where the build is. */
    static final class Progress {
        final int percent;
        final String what;
        /** Seconds, or -1 while nobody can know. */
        final long left;

        Progress(int percent, String what, long left) {
            this.percent = percent;
            this.what = what;
            this.left = left;
        }
    }

    interface Listener {
        void onProgress(Progress progress);
    }

    private static final String KIT = "kit.json";
    /** The shares of the bar: everything before the compiler, and the compiler. */
    private static final int BEFORE = 8;
    private static final int COMPILE = 91;
    private static final long MB = 1 << 20;
    /** What one compiler may need, and what the system keeps. */
    private static final long COMPILER_MB = 550;
    private static final long KEEP_MB = 900;

    private final Context context;
    private final Listener listener;
    private final File root;
    private final Set<Process> running = Collections.synchronizedSet(new HashSet<>());
    private final StringBuilder report = new StringBuilder();
    private JSONObject kit;
    private File kitFolder;
    private File work;
    private volatile boolean isStopped;
    /** Fewer compilers after the system ended one for want of memory. */
    private volatile int most = Integer.MAX_VALUE;

    GameBuild(Context context, Listener listener) {
        this.context = context.getApplicationContext();
        this.listener = listener;
        root = new File(this.context.getFilesDir(), "game-build");
    }

    // What the launcher asks

    private static JSONObject readKit(Context context) throws IOException {
        try (InputStream in = context.getAssets().open(KIT)) {
            return new JSONObject(new String(in.readAllBytes(), StandardCharsets.UTF_8));
        } catch (JSONException e) {
            throw new IOException(e);
        }
    }

    private static File codeFolder(Context context) {
        return new File(context.getFilesDir(), "game-code");
    }

    /** The game's library that this version of the app can use, or null when it has to be built. */
    static File library(Context context) {
        try {
            JSONObject kit = readKit(context);
            File library = new File(codeFolder(context), kit.getString("library"));
            byte[] id = Prefs.readAll(new File(codeFolder(context), "id"));
            return library.exists() && id != null && kit.getString("id").equals(new String(id, StandardCharsets.UTF_8)) ? library : null;
        } catch (IOException | JSONException e) {
            Log.e("untamed", "no build kit", e);
            return null;
        }
    }

    /** Which build kit this version of the app has, and which one the built game came from. */
    static String kitId(Context context) {
        byte[] id = Prefs.readAll(new File(codeFolder(context), "id"));
        String built = id == null ? "nothing built" : new String(id, StandardCharsets.UTF_8);
        try {
            return readKit(context).getString("id") + ", built from " + built;
        } catch (IOException | JSONException e) {
            return "none in this app, built from " + built;
        }
    }

    static File reportFile(Context context) {
        return new File(context.getExternalFilesDir(null), "game-build-report.txt");
    }

    // The build

    /** Ends the compilers. What they had finished is kept. */
    void stop() {
        isStopped = true;
        synchronized (running) {
            for (Process process : running) {
                process.destroyForcibly();
            }
        }
    }

    boolean isStopped() {
        return isStopped;
    }

    /** Builds the game from the disc. Returns normally when the library is in place. */
    void run(String disc) throws IOException {
        long start = SystemClock.elapsedRealtime();
        try {
            kit = readKit(context);
            String id = kit.getString("id");
            kitFolder = new File(root, "kit-" + id);
            work = new File(root, "work-" + id);
            removeOthers();
            if (root.getUsableSpace() < 1500 * MB) {
                throw new Problem("There is not enough free storage. The build needs about 1.5 GB for a few minutes, and gives it back.");
            }
            long at = SystemClock.elapsedRealtime();
            unpack();
            at = note("tools unpacked", at);
            recompile(disc);
            at = note("recompiled", at);
            compile();
            at = note("compiled", at);
            tell(99, "Putting the parts together", -1);
            link();
            note("linked", at);
            delete(root);
            note("the whole build", start);
            tell(100, "Done", 0);
        } catch (JSONException e) {
            throw new IOException(e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            isStopped = true;
        } catch (IOException e) {
            report.append(e).append('\n');
            throw e;
        } finally {
            keepReport();
        }
    }

    private void removeOthers() {
        File[] old = root.listFiles();
        if (old != null) {
            for (File file : old) {
                if (!file.equals(kitFolder) && !file.equals(work)) {
                    delete(file);
                }
            }
        }
        root.mkdirs();
    }

    private void unpack() throws IOException {
        File done = new File(kitFolder, ".done");
        if (done.exists()) {
            return;
        }
        tell(1, "Unpacking the tools", -1);
        delete(kitFolder);
        String inside = kitFolder.getCanonicalPath() + File.separator;
        try (ZipInputStream zip = new ZipInputStream(new BufferedInputStream(context.getAssets().open("kit.zip")))) {
            for (ZipEntry entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry()) {
                File file = new File(kitFolder, entry.getName());
                if (entry.isDirectory() || !file.getCanonicalPath().startsWith(inside)) {
                    continue;
                }
                file.getParentFile().mkdirs();
                try (OutputStream out = new FileOutputStream(file)) {
                    zip.transferTo(out);
                }
            }
        }
        done.createNewFile();
    }

    /** The disc's program to C++. */
    private void recompile(String disc) throws IOException, InterruptedException {
        File done = new File(work, ".recompiled");
        if (done.exists()) {
            return;
        }
        tell(3, "Reading the game's program from your disc", -1);
        delete(work);
        copy(new File(kitFolder, "port"), work);
        File assets = new File(work, "assets");
        assets.mkdirs();
        try (ParcelFileDescriptor file = Prefs.open(context, disc);
                FileInputStream stream = new FileInputStream(file.getFileDescriptor())) {
            Files.write(new File(assets, "default.xex").toPath(), Disc.open(stream.getChannel()).program());
        } catch (Disc.DiscException e) {
            throw new Problem("The game's program on the disc image is not the right one. Choose the disc image again.");
        }
        tell(4, "Translating the game's program", -1);
        Result result = start(Arrays.asList(program("librexglue.so"), "codegen", "untamed_manifest.toml", "--force"));
        if (isStopped) {
            return;
        }
        if (result.code != 0) {
            throw new IOException("the recompiler ended with " + result.code + "\n" + result.output);
        }
        done.createNewFile();
    }

    private void compile() throws IOException, InterruptedException, JSONException {
        if (isStopped) {
            return;
        }
        List<String> base = new ArrayList<>(Arrays.asList(program("libllvm.so"), "clang"));
        fill(kit.getJSONArray("compile"), base);
        File header = new File(work, "pch.h");
        File shared = new File(work, "pch.h.pch");
        if (!shared.exists()) {
            tell(BEFORE - 1, "Preparing the compiler", -1);
            Files.write(header.toPath(), "#include \"untamed_pch.h\"\n".getBytes(StandardCharsets.US_ASCII));
            File part = new File(work, "pch.part");
            List<String> command = new ArrayList<>(base);
            Collections.addAll(command, "-x", "c++-header", header.getPath(), "-o", part.getPath());
            Result result = start(command);
            if (isStopped) {
                return;
            }
            if (result.code != 0 || !part.renameTo(shared)) {
                throw new IOException("the compiler ended with " + result.code + "\n" + result.output);
            }
        }
        Collections.addAll(base, "-include-pch", shared.getPath());

        List<File> todo = sources();
        long all = 0;
        long done = 0;
        for (File source : todo) {
            all += source.length();
            done += object(source).exists() ? source.length() : 0;
        }
        todo.removeIf(source -> object(source).exists());
        // The big ones first, so that no core is left alone with one at the end.
        todo.sort((a, b) -> Long.compare(b.length(), a.length()));
        new Pool(base, todo, all, done).run();
    }

    /** Runs as many compilers at once as the device has room for. */
    private final class Pool {
        private final List<String> base;
        private final List<File> todo;
        private final long all;
        private final long before;
        private final long start = SystemClock.elapsedRealtime();
        private final int total;
        private long done;
        private int next;
        private int busy;
        private IOException problem;

        Pool(List<String> base, List<File> todo, long all, long done) throws IOException {
            this.base = base;
            this.todo = new ArrayList<>(todo);
            this.all = all;
            this.before = done;
            this.done = done;
            total = sources().size();
        }

        synchronized void run() throws IOException, InterruptedException {
            while (!isStopped && problem == null && (next < todo.size() || busy > 0)) {
                int room = room();
                while (next < todo.size() && busy < room) {
                    File source = todo.get(next++);
                    busy++;
                    new Thread(() -> one(source), "compiler").start();
                }
                show(room);
                wait(1000);
            }
            while (busy > 0) {
                wait(200);
            }
            if (problem != null) {
                throw problem;
            }
        }

        private void one(File source) {
            IOException failed = null;
            boolean again = false;
            try {
                File part = new File(source.getPath() + ".part");
                List<String> command = new ArrayList<>(base);
                Collections.addAll(command, "-c", source.getPath(), "-o", part.getPath());
                Result result = start(command);
                if (result.code == 0) {
                    if (!part.renameTo(object(source))) {
                        throw new IOException("cannot write " + object(source));
                    }
                } else if (result.code == 137 || result.code == 9) {
                    again = true;
                } else if (!isStopped) {
                    throw new IOException("the compiler ended with " + result.code + " at " + source.getName() + "\n" + result.output);
                }
            } catch (IOException e) {
                failed = e;
            } catch (InterruptedException e) {
                isStopped = true;
            }
            synchronized (this) {
                busy--;
                if (again && !isStopped) {
                    // The system ended it to get memory back.
                    most = Math.max(1, Math.min(most, busy + 1) - 1);
                    todo.add(source);
                    report.append("a compiler was ended by the system, at most ").append(most).append(" now\n");
                } else if (failed != null) {
                    problem = isStopped ? null : failed;
                } else if (!isStopped) {
                    done += source.length();
                }
                notifyAll();
            }
        }

        private void show(int room) {
            long now = SystemClock.elapsedRealtime() - start;
            // The first parts say little about the speed.
            long left = done - before > all / 25 ? now * (all - done) / (done - before) / 1000 : -1;
            int ready = total - (todo.size() - next) - busy;
            tell(BEFORE + (int) (COMPILE * done / Math.max(1, all)), String.format(Locale.ROOT, "Part %d of %d%s",
                    Math.min(total, ready + 1), total, room == 1 ? ", slowly: the device is hot or short of memory" : ""), left);
        }
    }

    private int room() {
        int cores = Runtime.getRuntime().availableProcessors();
        ActivityManager.MemoryInfo memory = new ActivityManager.MemoryInfo();
        context.getSystemService(ActivityManager.class).getMemoryInfo(memory);
        // What the compilers of now hold is not free, but is theirs.
        long free = memory.availMem / MB - KEEP_MB + running.size() * COMPILER_MB;
        int room = (int) Math.max(1, Math.min(Math.min(cores, most), free / COMPILER_MB));
        int heat = context.getSystemService(PowerManager.class).getCurrentThermalStatus();
        if (heat >= PowerManager.THERMAL_STATUS_CRITICAL) {
            return 1;
        }
        return heat >= PowerManager.THERMAL_STATUS_SEVERE ? Math.max(1, room / 2) : room;
    }

    private void link() throws IOException, InterruptedException, JSONException {
        if (isStopped) {
            return;
        }
        List<String> objects = new ArrayList<>();
        for (File source : sources()) {
            objects.add(object(source).getPath());
        }
        fill(kit.getJSONArray("host"), objects);
        File list = new File(work, "objects.rsp");
        try (FileWriter out = new FileWriter(list)) {
            for (String object : objects) {
                out.write('"' + object + "\"\n");
            }
        }
        File folder = codeFolder(context);
        folder.mkdirs();
        File part = new File(folder, "library.part");
        List<String> command = new ArrayList<>(Arrays.asList(program("libllvm.so"), "ld.lld"));
        fill(kit.getJSONArray("link"), command);
        command.replaceAll(word -> word.equals("{OBJECTS}") ? "@" + list.getPath() : word.replace("{OUT}", part.getPath()));
        Result result = start(command);
        if (isStopped) {
            return;
        }
        if (result.code != 0) {
            throw new IOException("the linker ended with " + result.code + "\n" + result.output);
        }
        if (part.length() < 10 * MB) {
            throw new IOException("the linker made only " + part.length() + " bytes\n" + result.output);
        }
        File id = new File(folder, "id");
        id.delete();
        if (!part.renameTo(new File(folder, kit.getString("library")))) {
            throw new IOException("cannot write to " + folder);
        }
        Files.write(id.toPath(), kit.getString("id").getBytes(StandardCharsets.UTF_8));
    }

    // The parts

    private List<File> sources() throws IOException {
        File folder = new File(work, kit.optString("sources"));
        File[] files = folder.listFiles((dir, name) -> name.endsWith(".cpp"));
        if (files == null || files.length == 0) {
            throw new IOException("no sources in " + folder);
        }
        Arrays.sort(files);
        return new ArrayList<>(Arrays.asList(files));
    }

    private static File object(File source) {
        return new File(source.getPath() + ".o");
    }

    private String program(String name) {
        return new File(context.getApplicationInfo().nativeLibraryDir, name).getPath();
    }

    private void fill(JSONArray words, List<String> into) throws JSONException {
        for (int i = 0; i < words.length(); i++) {
            into.add(words.getString(i).replace("{K}", kitFolder.getPath()).replace("{W}", work.getPath())
                    .replace("{N}", context.getApplicationInfo().nativeLibraryDir));
        }
    }

    private static final class Result {
        final int code;
        final String output;

        Result(int code, String output) {
            this.code = code;
            this.output = output;
        }
    }

    private Result start(List<String> command) throws IOException, InterruptedException {
        ProcessBuilder builder = new ProcessBuilder(command).directory(work).redirectErrorStream(true);
        Map<String, String> environment = builder.environment();
        environment.put("LD_LIBRARY_PATH", context.getApplicationInfo().nativeLibraryDir);
        environment.put("TMPDIR", context.getCacheDir().getPath());
        environment.put("HOME", context.getCacheDir().getPath());
        Process process = builder.start();
        running.add(process);
        try {
            if (isStopped) {
                process.destroyForcibly();
            }
            StringBuilder output = new StringBuilder();
            byte[] buffer = new byte[4096];
            try (InputStream in = process.getInputStream()) {
                for (int count = in.read(buffer); count >= 0; count = in.read(buffer)) {
                    if (output.length() < 8000) {
                        output.append(new String(buffer, 0, count, StandardCharsets.UTF_8));
                    }
                }
            } catch (IOException e) {
                // The stream closes when the process is ended from outside.
                Log.i("untamed", "a program of the build was ended");
            }
            return new Result(process.waitFor(), output.toString());
        } finally {
            running.remove(process);
        }
    }

    private void tell(int percent, String what, long left) {
        listener.onProgress(new Progress(percent, what, left));
    }

    private long note(String what, long since) {
        long now = SystemClock.elapsedRealtime();
        if (!isStopped) {
            report.append(String.format(Locale.ROOT, "%s: %.1f s%n", what, (now - since) / 1000.0));
        }
        return now;
    }

    private void keepReport() {
        String device = android.os.Build.MANUFACTURER + " " + android.os.Build.MODEL + ", Android " + android.os.Build.VERSION.RELEASE + "\n";
        try {
            Files.write(reportFile(context).toPath(), (device + report).getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
            Log.w("untamed", "no build report", e);
        }
        Log.i("untamed", "build: " + report);
    }

    private static void copy(File from, File to) throws IOException {
        File[] files = from.listFiles();
        if (files == null) {
            Files.copy(from.toPath(), to.toPath());
            return;
        }
        to.mkdirs();
        for (File file : files) {
            copy(file, new File(to, file.getName()));
        }
    }

    static void delete(File file) {
        File[] files = Files.isSymbolicLink(file.toPath()) ? null : file.listFiles();
        if (files != null) {
            for (File inside : files) {
                delete(inside);
            }
        }
        file.delete();
    }
}
