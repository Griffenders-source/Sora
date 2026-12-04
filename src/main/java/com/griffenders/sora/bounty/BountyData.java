package com.griffenders.sora.bounty;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class BountyData extends SavedData {
    private static final String FILE = "sora_bounties";

    String week = "";
    final List<String> contracts = new ArrayList<>();
    final Map<UUID, Map<String, Integer>> baselines = new HashMap<>();
    final Map<UUID, Set<String>> done = new HashMap<>();

    static BountyData get(MinecraftServer server) {
        return server.overworld().getDataStorage()
                .computeIfAbsent(new SavedData.Factory<>(BountyData::new, BountyData::load), FILE);
    }

    boolean isDone(UUID player, String contract) {
        return done.getOrDefault(player, Set.of()).contains(contract);
    }

    void newWeek(String week, List<String> contracts) {
        this.week = week;
        this.contracts.clear();
        this.contracts.addAll(contracts);
        baselines.clear();
        done.clear();
        setDirty();
    }

    private static BountyData load(CompoundTag tag, HolderLookup.Provider registries) {
        BountyData d = new BountyData();
        d.week = tag.getString("week");
        for (Tag t : tag.getList("contracts", Tag.TAG_STRING)) {
            d.contracts.add(t.getAsString());
        }
        for (Tag t : tag.getList("players", Tag.TAG_COMPOUND)) {
            CompoundTag p = (CompoundTag) t;
            UUID uuid = p.getUUID("uuid");
            CompoundTag base = p.getCompound("baselines");
            Map<String, Integer> map = new HashMap<>();
            for (String key : base.getAllKeys()) {
                map.put(key, base.getInt(key));
            }
            d.baselines.put(uuid, map);
            Set<String> finished = new HashSet<>();
            for (Tag f : p.getList("done", Tag.TAG_STRING)) {
                finished.add(f.getAsString());
            }
            d.done.put(uuid, finished);
        }
        return d;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putString("week", week);
        ListTag list = new ListTag();
        contracts.forEach(c -> list.add(StringTag.valueOf(c)));
        tag.put("contracts", list);
        Set<UUID> players = new HashSet<>(baselines.keySet());
        players.addAll(done.keySet());
        ListTag playerList = new ListTag();
        for (UUID uuid : players) {
            CompoundTag p = new CompoundTag();
            p.putUUID("uuid", uuid);
            CompoundTag base = new CompoundTag();
            baselines.getOrDefault(uuid, Map.of()).forEach(base::putInt);
            p.put("baselines", base);
            ListTag finished = new ListTag();
            done.getOrDefault(uuid, Set.of()).forEach(c -> finished.add(StringTag.valueOf(c)));
            p.put("done", finished);
            playerList.add(p);
        }
        tag.put("players", playerList);
        return tag;
    }
}
