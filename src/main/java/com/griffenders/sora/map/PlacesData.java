package com.griffenders.sora.map;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Places marked by players with /places. Kept in the world: BlueMap forgets API markers on reload. */
public final class PlacesData extends SavedData {
    private static final String FILE = "sora_places";

    public record Place(String name, String dimension, BlockPos pos, UUID author, String authorName) {
        public String key() {
            return key(name);
        }

        static String key(String name) {
            return name.trim().toLowerCase(Locale.ROOT);
        }
    }

    private final Map<String, Place> places = new LinkedHashMap<>();

    public static PlacesData get(MinecraftServer server) {
        return server.overworld().getDataStorage()
                .computeIfAbsent(new SavedData.Factory<>(PlacesData::new, PlacesData::load), FILE);
    }

    public Collection<Place> all() {
        return places.values();
    }

    public Optional<Place> find(String name) {
        return Optional.ofNullable(places.get(Place.key(name)));
    }

    public void add(Place place) {
        places.put(place.key(), place);
        setDirty();
    }

    public void remove(Place place) {
        places.remove(place.key());
        setDirty();
    }

    private static PlacesData load(CompoundTag tag, HolderLookup.Provider registries) {
        PlacesData d = new PlacesData();
        for (Tag t : tag.getList("places", Tag.TAG_COMPOUND)) {
            CompoundTag p = (CompoundTag) t;
            BlockPos pos = NbtUtils.readBlockPos(p, "pos").orElse(BlockPos.ZERO);
            d.add(new Place(p.getString("name"), p.getString("dimension"), pos, p.getUUID("author"), p.getString("author_name")));
        }
        return d;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (Place place : places.values()) {
            CompoundTag p = new CompoundTag();
            p.putString("name", place.name());
            p.putString("dimension", place.dimension());
            p.put("pos", NbtUtils.writeBlockPos(place.pos()));
            p.putUUID("author", place.author());
            p.putString("author_name", place.authorName());
            list.add(p);
        }
        tag.put("places", list);
        return tag;
    }
}
