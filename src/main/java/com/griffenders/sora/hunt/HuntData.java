package com.griffenders.sora.hunt;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.List;

public final class HuntData extends SavedData {
    private static final String FILE = "sora_hunt";

    boolean active;
    /** Index of the chest players are looking for. */
    int step;
    final List<BlockPos> route = new ArrayList<>();
    int stacks;
    long startedAt;
    long endedAt;

    static HuntData get(MinecraftServer server) {
        return server.overworld().getDataStorage()
                .computeIfAbsent(new SavedData.Factory<>(HuntData::new, HuntData::load), FILE);
    }

    BlockPos target() {
        return route.get(step);
    }

    boolean isLastStep() {
        return step == route.size() - 1;
    }

    void end() {
        active = false;
        endedAt = System.currentTimeMillis();
        setDirty();
    }

    private static HuntData load(CompoundTag tag, HolderLookup.Provider registries) {
        HuntData d = new HuntData();
        d.active = tag.getBoolean("active");
        d.step = tag.getInt("step");
        for (Tag t : tag.getList("route", Tag.TAG_LONG)) {
            d.route.add(BlockPos.of(((LongTag) t).getAsLong()));
        }
        d.stacks = tag.getInt("stacks");
        d.startedAt = tag.getLong("started_at");
        d.endedAt = tag.getLong("ended_at");
        // a broken save should not leave a hunt pointing past its route
        if (d.active && d.step >= d.route.size()) {
            d.active = false;
        }
        return d;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putBoolean("active", active);
        tag.putInt("step", step);
        ListTag positions = new ListTag();
        route.forEach(p -> positions.add(LongTag.valueOf(p.asLong())));
        tag.put("route", positions);
        tag.putInt("stacks", stacks);
        tag.putLong("started_at", startedAt);
        tag.putLong("ended_at", endedAt);
        return tag;
    }
}
