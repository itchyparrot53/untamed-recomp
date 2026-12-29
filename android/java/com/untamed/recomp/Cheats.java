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
 * The game's four cheat codes and some of our own. Each gives things for good, so one is off, waits for the game, or is
 * part of the save. The game gives them in its single player menus, and writes down which it found in the save
 * (port/src/cheats.cpp). Money is filled up again and again, so it is only on or off.
 */
enum Cheats {
    EVERYTHING("Everything in the shop", "Own all 796 things that the shop sells: 67 vehicles, 446 parts and 283 pieces of rider gear",
            "in Customize, where nothing has a price any more"),
    MONEY("Money", "$9,999,999, filled up again as you spend it", "at the top right in Customize"),
    GOLD("Gold vehicles", "10 golden and 2 platinum vehicles that the shop hides", "in Customize, on the first page, beside the normal ones"),
    SERIES("All series", "Every series of the X-Cross Tournament and the Event Series is open", "in Single Player"),
    SOARING("Monster truck", "The Born Free monster truck, with an eagle's head", "with a monster truck: Customize, Monster Truck, all the way left"),
    CRAZYLIKEA("Fox gear", "22 pieces of Fox Racing rider gear", "Customize, Customize Rider, then Fox Racing. Look at the colours: they say Available, not a price"),
    STICKERS("Graphics kits", "58 graphics kits for bikes and quads", "with a bike or quad: Customize, Vehicle Parts, Graphic Kits, THQ and Rainbow"),
    NOHANDS("Handlebars", "18 handlebars for bikes and quads", "with a bike or quad: Customize, Vehicle Parts, Handle Bars");

    /** The way to the page that all of them speak of. */
    static final String CUSTOMIZE = "Customize is under Single Player, Custom Event: pick an event, then press X on the page with your vehicle.";

    final String title;
    private final String what;
    private final String where;

    Cheats(String title, String what, String where) {
        this.title = title;
        this.what = what;
        this.where = where;
    }

    boolean isChosen(Prefs prefs) {
        return prefs.isOn("cheat " + name());
    }

    void choose(Prefs prefs, boolean on) {
        prefs.setOn("cheat " + name(), on);
    }

    /** True once the items are in the player's save. Money never is. */
    boolean isOwned(Context context) {
        return this != MONEY && reported(context).contains(name());
    }

    /** What the game wrote last about the player: the codes whose items they have, and MONEY when the purse was filled. */
    static List<String> reported(Context context) {
        byte[] codes = Prefs.readAll(report(context));
        return codes == null ? new ArrayList<>() : Arrays.asList(new String(codes, StandardCharsets.UTF_8).split("\\s+"));
    }

    String about(Context context, Prefs prefs) {
        String text = what + ". Find it " + (where.startsWith("Customize") ? "under " : "") + where + ". ";
        if (this == MONEY) {
            return text + "Switch it off and you keep what is left.";
        }
        if (isOwned(context)) {
            return text + "Unlocked, and part of your save now.";
        }
        return text + (isChosen(prefs) ? "You get it in the menus of Single Player. Until then you can switch it off again."
                : "This is for good: the game has no way to take it back.");
    }

    /** What to say when the game has given them. */
    static String arrived(List<Cheats> cheats) {
        if (cheats.size() == 1) {
            Cheats one = cheats.get(0);
            return one.title + ": you have it now. " + one.where.substring(0, 1).toUpperCase(java.util.Locale.ROOT) + one.where.substring(1) + ".";
        }
        List<String> titles = new ArrayList<>();
        for (Cheats cheat : cheats) {
            titles.add(cheat.title);
        }
        return "You have now: " + String.join(", ", titles) + ". Look in Custom Event, Customize Vehicle and Rider.";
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

    /** Another save may not have what the last one had. The game says it anew at its next start. */
    static void forget(Context context) {
        report(context).delete();
    }

    private static File folder(Context context) {
        return new File(context.getExternalFilesDir(null), "untamed");
    }

    /** Copies the save before the game puts something in it that cannot be taken out: before-cheats/SAVEGAME. */
    static void keepSave(Context context, Prefs prefs) {
        boolean isNew = false;
        for (Cheats cheat : values()) {
            isNew |= cheat != MONEY && cheat.isChosen(prefs) && !cheat.isOwned(context);
        }
        // Money is given at every start. Only the save from before the first time is worth keeping.
        isNew |= MONEY.isChosen(prefs) && !new File(folder(context), "before-cheats").exists();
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
