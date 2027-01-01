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
    EVERYTHING("Everything in the shop", "All 796 items in the shop: 67 vehicles, 446 parts and 283 pieces of rider gear",
            "in Customize, where everything is now free"),
    MONEY("Money", "$9,999,999, topped up as you spend it", "at the top right in Customize"),
    GOLD("Gold vehicles", "10 gold and 2 platinum vehicles that the shop hides", "in Customize, on the first page, next to the normal ones"),
    SERIES("All series", "Opens every series in the X-Cross Tournament and the Event Series", "in Single Player"),
    SOARING("Monster truck", "The Born Free monster truck, with an eagle's head", "under Customize, Monster Truck, all the way to the left (pick a "
            + "monster truck first)"),
    CRAZYLIKEA("Fox gear", "22 pieces of Fox Racing rider gear", "under Customize, Customize Rider, Fox Racing. The colours say Available instead "
            + "of a price"),
    STICKERS("Graphics kits", "58 graphics kits for bikes and quads", "under Customize, Vehicle Parts, Graphic Kits, THQ and Rainbow (pick a bike "
            + "or quad first)"),
    NOHANDS("Handlebars", "18 handlebars for bikes and quads", "under Customize, Vehicle Parts, Handle Bars (pick a bike or quad first)");

    /** The way to the page that all of them speak of. */
    static final String CUSTOMIZE = "To reach Customize, go to Single Player, then Custom Event, pick an event and press X on the page with your "
            + "vehicle.";

    final String title;
    private final String what;
    private final String where;

    Cheats(String title, String what, String where) {
        this.title = title;
        this.what = what;
        this.where = where;
    }

    boolean isChosen(Prefs prefs) {
        return prefs.isOn(key(prefs.playingSave()));
    }

    /** Each save has switches of its own. The first has the names from before there were several. */
    private String key(String save) {
        return "cheat " + name() + (save.equals(SaveList.FIRST) ? "" : " " + save);
    }

    void choose(Prefs prefs, boolean on) {
        prefs.setOn(key(prefs.playingSave()), on);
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
        String text = what + ". Look " + where + ". ";
        if (this == MONEY) {
            return text + "Switch it off and you keep whatever is left.";
        }
        if (isOwned(context)) {
            return text + "It's already unlocked and saved.";
        }
        return text + (isChosen(prefs) ? "It unlocks when you open Single Player. You can still switch it off until then."
                : "Once it's in your save, it can't be taken out again.");
    }

    /** What to say when the game has given them. */
    static String arrived(List<Cheats> cheats) {
        if (cheats.size() == 1) {
            Cheats one = cheats.get(0);
            return "Unlocked: " + one.title + ". Look " + one.where + ".";
        }
        List<String> titles = new ArrayList<>();
        for (Cheats cheat : cheats) {
            titles.add(cheat.title);
        }
        return "Unlocked: " + String.join(", ", titles) + ". Look in Custom Event, under Customize Vehicle and Rider.";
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

    /** For a save that is new or gone: nothing is switched on. */
    static void forget(Context context, String save) {
        Prefs prefs = new Prefs(context);
        for (Cheats cheat : values()) {
            prefs.setOn(cheat.key(save), false);
        }
    }

    /** A copy of a save has the switches of the first one. */
    static void copy(Context context, String from, String to) {
        Prefs prefs = new Prefs(context);
        for (Cheats cheat : values()) {
            prefs.setOn(cheat.key(to), prefs.isOn(cheat.key(from)));
        }
    }

    private static File copies(Context context, Prefs prefs) {
        String save = prefs.playingSave();
        return new File(folder(context), save.equals(SaveList.FIRST) ? "before-cheats" : "before-cheats-" + save);
    }

    private static File folder(Context context) {
        return new File(context.getExternalFilesDir(null), "untamed");
    }

    /** Copies the save before the game puts something in it that cannot be taken out: before-cheats/PROFILE/SAVEGAME. */
    static void keepSave(Context context, Prefs prefs) {
        boolean isNew = false;
        for (Cheats cheat : values()) {
            isNew |= cheat != MONEY && cheat.isChosen(prefs) && !cheat.isOwned(context);
        }
        // Money is given at every start. Only the save from before the first time is worth keeping.
        isNew |= MONEY.isChosen(prefs) && !copies(context, prefs).exists();
        File[] players = new File(folder(context), "user").listFiles();
        if (!isNew || players == null) {
            return;
        }
        for (File player : players) {
            File save = new File(player, "545107DE/00000001/MX08SaveGame/SAVEGAME");
            if (save.isFile()) {
                File copy = new File(copies(context, prefs), player.getName() + "/SAVEGAME");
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
