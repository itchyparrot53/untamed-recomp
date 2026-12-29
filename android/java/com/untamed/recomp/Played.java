package com.untamed.recomp;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.Locale;

/**
 * When the game was last played and for how long in all. A file of its own, as the game runs in a process of its own and is
 * the only one that writes it: "seconds in all, time of the last sign of life, whether that run ended properly".
 */
final class Played {
    private final File file;
    private long seconds;
    private long last;
    private boolean isEnded = true;

    Played(File file) {
        this.file = file;
        try {
            String[] parts = new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8).trim().split(" ");
            long inAll = Long.parseLong(parts[0]);
            long when = Long.parseLong(parts[1]);
            isEnded = parts[2].equals("1");
            seconds = Math.max(0, inAll);
            last = when;
        } catch (IOException | RuntimeException e) {
            // Never played, or not readable: starts at nothing.
        }
    }

    boolean isKnown() {
        return last > 0;
    }

    boolean isEnded() {
        return isEnded;
    }

    /** Adds time of play, up to now. */
    void add(long more, long now, boolean ended) {
        seconds += Math.max(0, more);
        last = now;
        isEnded = ended;
        File next = new File(file.getPath() + ".new");
        try {
            Files.write(next.toPath(), (seconds + " " + last + " " + (isEnded ? 1 : 0)).getBytes(StandardCharsets.UTF_8));
            Files.move(next.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            // Only a number to look at. The game goes on.
        }
    }

    String when(long now, ZoneId zone) {
        return day(last, now, zone);
    }

    /** "3 h 20 min". */
    String length() {
        long minutes = seconds / 60;
        return minutes < 1 ? "less than a minute" : minutes < 60 ? minutes + " min" : minutes % 60 == 0 ? minutes / 60 + " h" : minutes / 60 + " h " + minutes % 60 + " min";
    }

    /** "today at 21:14", "yesterday at 9:05", "on 3 May" or "on 3 May 2025". */
    static String day(long time, long now, ZoneId zone) {
        ZonedDateTime then = Instant.ofEpochMilli(time).atZone(zone);
        LocalDate today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate();
        long days = ChronoUnit.DAYS.between(then.toLocalDate(), today);
        String clock = then.format(DateTimeFormatter.ofPattern("H:mm", Locale.ROOT));
        if (days == 0 || days == 1) {
            return (days == 0 ? "today at " : "yesterday at ") + clock;
        }
        return "on " + then.format(DateTimeFormatter.ofPattern(then.getYear() == today.getYear() ? "d MMMM" : "d MMMM yyyy", Locale.ENGLISH));
    }
}
