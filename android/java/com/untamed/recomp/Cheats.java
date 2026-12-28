package com.untamed.recomp;

import android.content.Context;
import android.util.Log;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * The game's cheat codes. Each gives items for good, so one is off, waits for the game, or is part of the save. The game
 * gives them when its single player menu opens, and writes down which it found in the save (port/src/cheats.cpp).
 */
enum Cheats {
    SOARING("Monster truck", "The Born Free monster truck"),
    CRAZYLIKEA("Fox gear", "22 pieces of Fox Racing rider gear"),
    STICKERS("Graphics kits", "58 graphics kits for bikes and quads"),
    NOHANDS("Handlebars", "18 handlebars for bikes and quads");

    final String title;
    private final String what;

    Cheats(String title, String what) {
        this.title = title;
        this.what = what;
    }

    boolean isChosen(Prefs prefs) {
        return prefs.isOn("cheat " + name());
    }

    void choose(Prefs prefs, boolean on) {
        prefs.setOn("cheat " + name(), on);
    }

    /** True once the items are in the player's save. */
    boolean isOwned(Context context) {
        byte[] codes = Prefs.readAll(report(context));
        return codes != null && Arrays.asList(new String(codes, StandardCharsets.UTF_8).split("\\s+")).contains(name());
    }

    String about(Context context, Prefs prefs) {
        if (isOwned(context)) {
            return what + ". Unlocked, and part of your save now. The game has no way to take it back.";
        }
        if (isChosen(prefs)) {
            return what + ". On: you get this, free, when you next open Single Player with a save. Until then you can switch it off again.";
        }
        return what + ". Off. Press to get this, free, in your save. That is for good: the game has no way to take it back.";
    }

    /** The codes for the game to use. */
    static String chosen(Prefs prefs) {
        List<String> codes = new ArrayList<>();
        for (Cheats cheat : values()) {
            if (cheat.isChosen(prefs)) {
                codes.add(cheat.name());
            }
        }
        return String.join(",", codes);
    }

    static File report(Context context) {
        return new File(folder(context), "cheats.txt");
    }

    private static File folder(Context context) {
        return new File(context.getExternalFilesDir(null), "untamed");
    }

    /** Copies the save before the game puts something in it that cannot be taken out: before-cheats/SAVEGAME. */
    static void keepSave(Context context, Prefs prefs) {
        boolean isNew = false;
        for (Cheats cheat : values()) {
            isNew |= cheat.isChosen(prefs) && !cheat.isOwned(context);
        }
        File[] players = new File(folder(context), "user").listFiles();
        if (!isNew || players == null) {
            return;
        }
        for (File player : players) {
            File save = new File(player, "545107DE/00000001/MX08SaveGame/SAVEGAME");
            if (save.isFile()) {
                File copy = new File(folder(context), "before-cheats/" + player.getName() + "/SAVEGAME");
                try {
                    Files.createDirectories(copy.getParentFile().toPath());
                    Files.copy(save.toPath(), copy.toPath(), StandardCopyOption.REPLACE_EXISTING);
                } catch (IOException e) {
                    Log.w("untamed", "no copy of the save", e);
                }
            }
        }
    }
}
