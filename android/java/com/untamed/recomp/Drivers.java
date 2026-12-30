package com.untamed.recomp;

import android.content.Context;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Graphics drivers for Adreno chips, in the "Adreno Tools" form that emulators use: a zip with meta.json and one library.
 * The app carries none. It fetches one from its maker's own page when the player asks, and checks it, or takes a file.
 */
final class Drivers {
    /** The phone's own. */
    static final String SYSTEM = "";

    static final class Offer {
        final String id;
        final String name;
        final String about;
        final String url;
        final String sha256;
        /** The first Android version with all that the driver calls. */
        final int minSdk;

        Offer(String id, String name, String about, String url, String sha256, int minSdk) {
            this.id = id;
            this.name = name;
            this.about = about;
            this.url = url;
            this.sha256 = sha256;
            this.minSdk = minSdk;
        }
    }

    private static final String PURPLE = "https://github.com/MrPurple666/purple-turnip/releases/download/";
    private static final String STEVEN = "https://github.com/StevenMXZ/Adreno-Tools-Drivers/releases/download/";
    // Measured on an AYN Thor (Adreno 740, Android 13), the same ride on Medium and High: R4 49 and 28 frames a second,
    // R2 about 47 and 27, the built-in driver 42 and 25. MrPurple T31v2 was slower than the built-in one in an older version.
    static final Offer[] OFFERS = {
        new Offer("stevenmxz-27-r4", "StevenMXZ Turnip v27.0.0-R4",
                "The best choice for this game on an AYN Thor, and the fastest we measured.",
                STEVEN + "v27-r4/Turnip_v27.0.0-R4.zip",
                "d4405b137f5938ee5de11f70a718bd81786d1607420e205d62ad35d63ea4aed6", 30),
        new Offer("stevenmxz-27-r2", "StevenMXZ Turnip v27.0.0-R2",
                "An older version that's nearly as fast on an AYN Thor. Try it if the newer one gives you "
                        + "trouble.",
                STEVEN + "v39/Turnip_v27.0.0-R2.zip",
                "8d30be022582d0c03b1918c019540491d00439e14e9e5e1359fe0bb19004f781", 30),
        new Offer("mrpurple-t31v2", "MrPurple Turnip T31v2",
                "MrPurple's newest. On an AYN Thor it was slightly slower than the built-in driver in this game.",
                PURPLE + "vturnip_mrpurple_T31v2-toasted.adpkg/turnip_mrpurple_T31v2-toasted.adpkg.zip",
                "f49f0b19e69220e7bd799094cc44c60cdea7451330c9c0ed43fb802095bfd610", 30),
        // It calls qsort_r, which Android has since version 16. On older ones the loader falls back to the phone's driver.
        new Offer("mrpurple-t31v1", "MrPurple Turnip T31v1",
                "The one MrPurple recommends for native ports like this. Not tested with this game yet.",
                PURPLE + "vturnip_mrpurple_T31-toasted.adpkg/turnip_mrpurple_T31v1-toasted.adpkg.zip",
                "2e7734b8515d012e6ebc5d74d4ca72e9daaf1b6791a4e062c0cba62dc113a755", 36),
    };

    /** The best driver for this game on an Adreno 740, as far as it was tried. SYSTEM is the phone's own. */
    private static final String BEST = "stevenmxz-27-r4";
    /** Why, for the player. */
    static final String WHY = "On an AYN Thor the recommended driver runs this game about 15% faster than the built-in one, "
            + "and the picture is the same.";

    private static final int MOST = 96 << 20;

    private Drivers() {
    }

    static final class Driver {
        final String id;
        final String name;

        Driver(String id, String name) {
            this.id = id;
            this.name = name;
        }
    }

    private static File folder(Context context) {
        return new File(context.getFilesDir(), "drivers");
    }

    /** What is on the device, without the phone's own. */
    static List<Driver> installed(Context context) {
        List<Driver> list = new ArrayList<>();
        File[] folders = folder(context).listFiles();
        if (folders != null) {
            java.util.Arrays.sort(folders);
            for (File one : folders) {
                if (library(context, one.getName()) != null) {
                    list.add(new Driver(one.getName(), meta(one).optString("name", one.getName())));
                }
            }
        }
        return list;
    }

    /** The library of a driver, or null. */
    static File library(Context context, String id) {
        if (id.isEmpty() || id.contains("/") || id.startsWith(".")) {
            return null;
        }
        File one = new File(folder(context), id);
        String name = meta(one).optString("libraryName");
        File library = new File(one, name);
        return name.isEmpty() || name.contains("/") || !library.isFile() ? null : library;
    }

    private static JSONObject meta(File folder) {
        byte[] text = Prefs.readAll(new File(folder, "meta.json"));
        try {
            return new JSONObject(text == null ? "{}" : new String(text, StandardCharsets.UTF_8));
        } catch (JSONException e) {
            return new JSONObject();
        }
    }

    static void remove(Context context, String id) {
        if (library(context, id) != null) {
            GameBuild.delete(new File(folder(context), id));
        }
    }

    /** Fetches a driver from its maker. Not on the main thread. */
    static void fetch(Context context, Offer offer) throws IOException {
        HttpURLConnection connection = (HttpURLConnection) new URL(offer.url).openConnection();
        connection.setConnectTimeout(15000);
        connection.setReadTimeout(20000);
        byte[] zip;
        try (InputStream in = connection.getInputStream()) {
            zip = readUpTo(in, MOST);
        } finally {
            connection.disconnect();
        }
        if (!sha256(zip).equals(offer.sha256)) {
            throw new GameBuild.Problem("The download wasn't the driver this app expected, so it was deleted.");
        }
        install(context, zip, offer.id);
    }

    /** Takes a driver out of its zip. Returns its id. */
    static String install(Context context, byte[] zip, String wanted) throws IOException {
        JSONObject meta = null;
        try {
            byte[] text = find(zip, "meta.json");
            meta = text == null ? null : new JSONObject(new String(text, StandardCharsets.UTF_8));
        } catch (JSONException e) {
            android.util.Log.w("untamed", "driver description", e);
        }
        String name = meta == null ? "" : meta.optString("libraryName");
        byte[] library = name.isEmpty() || name.contains("/") || name.contains("\\") ? null : find(zip, name);
        // An ELF file for 64 bit ARM.
        if (library == null || library.length < 64 || library[0] != 0x7F || library[1] != 'E' || library[4] != 2
                || (library[18] & 0xFF) != 0xB7) {
            throw new GameBuild.Problem("This isn't a graphics driver package. It should be a .zip with a meta.json and a .so file inside.");
        }
        if (meta.optInt("minApi", 0) > android.os.Build.VERSION.SDK_INT) {
            throw new GameBuild.Problem("This driver needs a newer version of Android than this device has.");
        }
        String id = wanted != null ? wanted : "file-" + sha256(library).substring(0, 12);
        File to = new File(folder(context), id);
        GameBuild.delete(to);
        to.mkdirs();
        File file = new File(to, name);
        Files.write(file.toPath(), library);
        file.setReadOnly();
        Files.write(new File(to, "meta.json").toPath(), meta.toString().getBytes(StandardCharsets.UTF_8));
        return id;
    }

    private static byte[] find(byte[] zip, String name) throws IOException {
        try (ZipInputStream in = new ZipInputStream(new ByteArrayInputStream(zip))) {
            for (ZipEntry entry = in.getNextEntry(); entry != null; entry = in.getNextEntry()) {
                String path = entry.getName();
                if (path.substring(path.lastIndexOf('/') + 1).equals(name)) {
                    return readUpTo(in, MOST);
                }
            }
        }
        return null;
    }

    static byte[] readUpTo(InputStream in, int most) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[1 << 16];
        for (int count = in.read(buffer); count >= 0; count = in.read(buffer)) {
            out.write(buffer, 0, count);
            if (out.size() > most) {
                throw new GameBuild.Problem("This file is too big to be a graphics driver.");
            }
        }
        return out.toByteArray();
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

    /** Whether this is the driver to recommend on this device. Only the Adreno 740 was tried, so only its family gets a recommendation. */
    static boolean isBest(String id) {
        byte[] name = Prefs.readAll(new File("/sys/class/kgsl/kgsl-3d0/gpu_model"));
        return id.equals(BEST) && name != null && new String(name, StandardCharsets.UTF_8).startsWith("Adreno7");
    }

    /** The driver to download and use instead of the phone's own, or null when the phone's own is the best or nothing is known. */
    static Offer recommended() {
        for (Offer offer : OFFERS) {
            if (isBest(offer.id) && android.os.Build.VERSION.SDK_INT >= offer.minSdk) {
                return offer;
            }
        }
        return null;
    }

    /** Whether this device can use another driver at all: the drivers are for Adreno chips. */
    static boolean isPossible() {
        return new File("/dev/kgsl-3d0").exists() || "qcom".equals(android.os.Build.HARDWARE)
                || android.os.Build.SOC_MANUFACTURER.toLowerCase(Locale.ROOT).startsWith("q");
    }
}
