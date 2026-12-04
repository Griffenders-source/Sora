package com.griffenders.sora.holiday;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/** What was already done for each holiday: announcement, gifts, daily event. */
public final class HolidayData extends SavedData {
    private static final String FILE = "sora_holidays";
    // a holiday comes back once a year, older entries are of no use
    private static final long KEEP_MILLIS = TimeUnit.DAYS.toMillis(400);

    private final Map<String, Long> done = new HashMap<>();

    static HolidayData get(MinecraftServer server) {
        return server.overworld().getDataStorage()
                .computeIfAbsent(new SavedData.Factory<>(HolidayData::new, HolidayData::load), FILE);
    }

    boolean isDone(String key) {
        return done.containsKey(key);
    }

    /** @return false if it was already done */
    boolean markDone(String key) {
        if (done.putIfAbsent(key, System.currentTimeMillis()) != null) {
            return false;
        }
        setDirty();
        return true;
    }

    private static HolidayData load(CompoundTag tag, HolderLookup.Provider registries) {
        HolidayData d = new HolidayData();
        long oldest = System.currentTimeMillis() - KEEP_MILLIS;
        for (String key : tag.getAllKeys()) {
            long time = tag.getLong(key);
            if (time > oldest) {
                d.done.put(key, time);
            }
        }
        return d;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        done.forEach(tag::putLong);
        return tag;
    }
}
