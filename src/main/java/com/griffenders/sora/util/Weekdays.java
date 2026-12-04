package com.griffenders.sora.util;

import com.griffenders.sora.Sora;
import org.jetbrains.annotations.Nullable;

import java.time.DayOfWeek;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

public final class Weekdays {
    private static final Set<String> warned = new HashSet<>();

    private Weekdays() {
    }

    /** "saturday", "SATURDAY "... The fallback is used, with one warning, for anything else. */
    public static DayOfWeek parse(@Nullable String name, DayOfWeek fallback) {
        String wanted = name == null ? "" : name.trim().toUpperCase(Locale.ROOT);
        for (DayOfWeek day : DayOfWeek.values()) {
            if (day.name().equals(wanted)) {
                return day;
            }
        }
        if (warned.add(wanted)) {
            Sora.LOGGER.warn("Unknown day '{}' in a Sora config, using {}", name, fallback);
        }
        return fallback;
    }
}
