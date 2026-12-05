package com.griffenders.sora.particle;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** The effect each player chose to wear. */
public final class ParticlesData extends SavedData {
    private static final String FILE = "sora_particles";

    private final Map<UUID, String> worn = new HashMap<>();

    static ParticlesData get(MinecraftServer server) {
        return server.overworld().getDataStorage()
                .computeIfAbsent(new SavedData.Factory<>(ParticlesData::new, ParticlesData::load), FILE);
    }

    @Nullable
    String worn(UUID player) {
        return worn.get(player);
    }

    boolean isEmpty() {
        return worn.isEmpty();
    }

    void wear(UUID player, @Nullable String effect) {
        if (effect == null) {
            worn.remove(player);
        } else {
            worn.put(player, effect);
        }
        setDirty();
    }

    private static ParticlesData load(CompoundTag tag, HolderLookup.Provider registries) {
        ParticlesData d = new ParticlesData();
        for (String key : tag.getAllKeys()) {
            try {
                d.worn.put(UUID.fromString(key), tag.getString(key));
            } catch (IllegalArgumentException ignored) {
                // edited by hand
            }
        }
        return d;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        worn.forEach((uuid, effect) -> tag.putString(uuid.toString(), effect));
        return tag;
    }
}
