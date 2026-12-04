package com.griffenders.sora.goal;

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

public final class GoalsData extends SavedData {
    private static final String FILE = "sora_goals";

    String goalId = "";
    String lastGoalId = "";
    long startedAt;
    long nextGoalAt;
    int milestone;
    final Map<UUID, Long> contributions = new HashMap<>();
    // stat goals count from where each player stood the first time they were seen during the goal
    final Map<UUID, Integer> baselines = new HashMap<>();
    // rewards for players who were offline when the goal was reached
    final Set<UUID> pendingRewards = new HashSet<>();

    static GoalsData get(MinecraftServer server) {
        return server.overworld().getDataStorage()
                .computeIfAbsent(new SavedData.Factory<>(GoalsData::new, GoalsData::load), FILE);
    }

    long progress() {
        return contributions.values().stream().mapToLong(Long::longValue).sum();
    }

    void clear() {
        lastGoalId = goalId;
        goalId = "";
        milestone = 0;
        contributions.clear();
        baselines.clear();
        setDirty();
    }

    private static GoalsData load(CompoundTag tag, HolderLookup.Provider registries) {
        GoalsData d = new GoalsData();
        d.goalId = tag.getString("goal");
        d.lastGoalId = tag.getString("last_goal");
        d.startedAt = tag.getLong("started_at");
        d.nextGoalAt = tag.getLong("next_goal_at");
        d.milestone = tag.getInt("milestone");
        for (Tag t : tag.getList("players", Tag.TAG_COMPOUND)) {
            CompoundTag p = (CompoundTag) t;
            UUID uuid = p.getUUID("uuid");
            d.contributions.put(uuid, p.getLong("contribution"));
            if (p.contains("baseline")) {
                d.baselines.put(uuid, p.getInt("baseline"));
            }
        }
        for (Tag t : tag.getList("pending_rewards", Tag.TAG_INT_ARRAY)) {
            d.pendingRewards.add(NbtUtils.loadUUID(t));
        }
        return d;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putString("goal", goalId);
        tag.putString("last_goal", lastGoalId);
        tag.putLong("started_at", startedAt);
        tag.putLong("next_goal_at", nextGoalAt);
        tag.putInt("milestone", milestone);
        Set<UUID> players = new HashSet<>(contributions.keySet());
        players.addAll(baselines.keySet());
        ListTag list = new ListTag();
        for (UUID uuid : players) {
            CompoundTag p = new CompoundTag();
            p.putUUID("uuid", uuid);
            p.putLong("contribution", contributions.getOrDefault(uuid, 0L));
            if (baselines.containsKey(uuid)) {
                p.putInt("baseline", baselines.get(uuid));
            }
            list.add(p);
        }
        tag.put("players", list);
        ListTag pending = new ListTag();
        pendingRewards.forEach(uuid -> pending.add(NbtUtils.createUUID(uuid)));
        tag.put("pending_rewards", pending);
        return tag;
    }
}
