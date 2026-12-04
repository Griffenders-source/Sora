package com.griffenders.sora.summary;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Where each player stood when the week started, and the last summary for those who missed it. */
public final class SummaryData extends SavedData {
    private static final String FILE = "sora_summary";

    record Snapshot(long playtime, int deaths, int advancements, int quests) {
        static final Snapshot EMPTY = new Snapshot(0, 0, 0, 0);
    }

    long lastRun;
    final Map<UUID, Snapshot> snapshot = new HashMap<>();
    CompoundTag last = new CompoundTag();
    final Set<UUID> seen = new HashSet<>();

    static SummaryData get(MinecraftServer server) {
        return server.overworld().getDataStorage()
                .computeIfAbsent(new SavedData.Factory<>(SummaryData::new, SummaryData::load), FILE);
    }

    private static SummaryData load(CompoundTag tag, HolderLookup.Provider registries) {
        SummaryData d = new SummaryData();
        d.lastRun = tag.getLong("last_run");
        for (Tag t : tag.getList("snapshot", Tag.TAG_COMPOUND)) {
            CompoundTag entry = (CompoundTag) t;
            d.snapshot.put(entry.getUUID("uuid"), new Snapshot(entry.getLong("playtime"), entry.getInt("deaths"),
                    entry.getInt("advancements"), entry.getInt("quests")));
        }
        d.last = tag.getCompound("last");
        for (Tag t : tag.getList("seen", Tag.TAG_INT_ARRAY)) {
            d.seen.add(NbtUtils.loadUUID(t));
        }
        return d;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putLong("last_run", lastRun);
        ListTag players = new ListTag();
        snapshot.forEach((uuid, s) -> {
            CompoundTag entry = new CompoundTag();
            entry.putUUID("uuid", uuid);
            entry.putLong("playtime", s.playtime());
            entry.putInt("deaths", s.deaths());
            entry.putInt("advancements", s.advancements());
            entry.putInt("quests", s.quests());
            players.add(entry);
        });
        tag.put("snapshot", players);
        tag.put("last", last);
        ListTag seenList = new ListTag();
        seen.forEach(uuid -> seenList.add(NbtUtils.createUUID(uuid)));
        tag.put("seen", seenList);
        return tag;
    }
}
