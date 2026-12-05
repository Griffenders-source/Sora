package com.griffenders.sora.player;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Login streaks and who already got the first join kit. */
public final class LoginData extends SavedData {
    private static final String FILE = "sora_logins";

    record Streak(long lastDay, int days) {
    }

    final Map<UUID, Streak> streaks = new HashMap<>();
    final Set<UUID> kitGiven = new HashSet<>();

    static LoginData get(MinecraftServer server) {
        return server.overworld().getDataStorage()
                .computeIfAbsent(new SavedData.Factory<>(LoginData::new, LoginData::load), FILE);
    }

    private static LoginData load(CompoundTag tag, HolderLookup.Provider registries) {
        LoginData d = new LoginData();
        CompoundTag streaks = tag.getCompound("streaks");
        for (String key : streaks.getAllKeys()) {
            CompoundTag s = streaks.getCompound(key);
            d.streaks.put(UUID.fromString(key), new Streak(s.getLong("last_day"), s.getInt("days")));
        }
        CompoundTag kits = tag.getCompound("kit_given");
        kits.getAllKeys().forEach(key -> d.kitGiven.add(UUID.fromString(key)));
        return d;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        CompoundTag streakTag = new CompoundTag();
        streaks.forEach((uuid, streak) -> {
            CompoundTag s = new CompoundTag();
            s.putLong("last_day", streak.lastDay());
            s.putInt("days", streak.days());
            streakTag.put(uuid.toString(), s);
        });
        tag.put("streaks", streakTag);
        CompoundTag kits = new CompoundTag();
        kitGiven.forEach(uuid -> kits.putBoolean(uuid.toString(), true));
        tag.put("kit_given", kits);
        return tag;
    }
}
