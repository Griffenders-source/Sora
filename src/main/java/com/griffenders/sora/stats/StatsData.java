package com.griffenders.sora.stats;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.Collections;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Stored with the world, in data/sora_stats.dat. */
public final class StatsData extends SavedData {
    private static final String FILE = "sora_stats";

    private final Map<UUID, PlayerStats> players = new HashMap<>();

    public static StatsData get(MinecraftServer server) {
        return server.overworld().getDataStorage()
                .computeIfAbsent(new SavedData.Factory<>(StatsData::new, StatsData::load), FILE);
    }

    private static StatsData load(CompoundTag tag, HolderLookup.Provider registries) {
        StatsData data = new StatsData();
        CompoundTag list = tag.getCompound("players");
        for (String key : list.getAllKeys()) {
            try {
                data.players.put(UUID.fromString(key), PlayerStats.load(list.getCompound(key)));
            } catch (IllegalArgumentException ignored) {
                // not a UUID, someone edited the file by hand
            }
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        CompoundTag list = new CompoundTag();
        players.forEach((uuid, stats) -> list.put(uuid.toString(), stats.save()));
        tag.put("players", list);
        return tag;
    }

    PlayerStats getOrCreate(UUID uuid, String name) {
        return players.computeIfAbsent(uuid, id -> new PlayerStats(name, System.currentTimeMillis()));
    }

    public Optional<PlayerStats> get(UUID uuid) {
        return Optional.ofNullable(players.get(uuid));
    }

    public Optional<Map.Entry<UUID, PlayerStats>> findByName(String name) {
        String wanted = name.toLowerCase(Locale.ROOT);
        return players.entrySet().stream()
                .filter(e -> e.getValue().name.toLowerCase(Locale.ROOT).equals(wanted))
                .findFirst();
    }

    public Map<UUID, PlayerStats> all() {
        return Collections.unmodifiableMap(players);
    }
}
