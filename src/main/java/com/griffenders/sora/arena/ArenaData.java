package com.griffenders.sora.arena;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Where the arena is, and the best wave ever reached. */
public final class ArenaData extends SavedData {
    private static final String FILE = "sora_arena";

    @Nullable
    ResourceKey<Level> dimension;
    Vec3 center = Vec3.ZERO;
    int record;
    String recordPlayers = "";

    static ArenaData get(MinecraftServer server) {
        return server.overworld().getDataStorage()
                .computeIfAbsent(new SavedData.Factory<>(ArenaData::new, ArenaData::load), FILE);
    }

    private static ArenaData load(CompoundTag tag, HolderLookup.Provider registries) {
        ArenaData d = new ArenaData();
        ResourceLocation id = ResourceLocation.tryParse(tag.getString("dimension"));
        if (id != null && tag.contains("x")) {
            d.dimension = ResourceKey.create(Registries.DIMENSION, id);
            d.center = new Vec3(tag.getDouble("x"), tag.getDouble("y"), tag.getDouble("z"));
        }
        d.record = tag.getInt("record");
        d.recordPlayers = tag.getString("record_players");
        return d;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        if (dimension != null) {
            tag.putString("dimension", dimension.location().toString());
            tag.putDouble("x", center.x);
            tag.putDouble("y", center.y);
            tag.putDouble("z", center.z);
        }
        tag.putInt("record", record);
        tag.putString("record_players", recordPlayers);
        return tag;
    }
}
