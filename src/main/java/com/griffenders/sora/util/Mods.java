package com.griffenders.sora.util;

import net.neoforged.fml.ModList;

import java.util.List;

public final class Mods {
    private Mods() {
    }

    /** The mod ids of the list that are not installed. */
    public static List<String> missing(List<String> ids) {
        return ids.stream().filter(id -> !ModList.get().isLoaded(id)).toList();
    }
}
