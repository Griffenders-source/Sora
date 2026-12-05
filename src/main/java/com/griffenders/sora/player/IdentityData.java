package com.griffenders.sora.player;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** Nicknames and roles given to players. */
public final class IdentityData extends SavedData {
    private static final String FILE = "sora_identity";

    final Map<UUID, String> nicknames = new HashMap<>();
    final Map<UUID, Set<String>> roles = new HashMap<>();

    static IdentityData get(MinecraftServer server) {
        return server.overworld().getDataStorage()
                .computeIfAbsent(new SavedData.Factory<>(IdentityData::new, IdentityData::load), FILE);
    }

    private static IdentityData load(CompoundTag tag, HolderLookup.Provider registries) {
        IdentityData d = new IdentityData();
        CompoundTag nicks = tag.getCompound("nicknames");
        for (String key : nicks.getAllKeys()) {
            parse(key).ifPresent(uuid -> d.nicknames.put(uuid, nicks.getString(key)));
        }
        CompoundTag roles = tag.getCompound("roles");
        for (String key : roles.getAllKeys()) {
            Set<String> ids = new LinkedHashSet<>();
            for (Tag t : roles.getList(key, Tag.TAG_STRING)) {
                ids.add(t.getAsString());
            }
            parse(key).ifPresent(uuid -> d.roles.put(uuid, ids));
        }
        return d;
    }

    private static Optional<UUID> parse(String uuid) {
        try {
            return Optional.of(UUID.fromString(uuid));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        CompoundTag nicks = new CompoundTag();
        nicknames.forEach((uuid, nick) -> nicks.putString(uuid.toString(), nick));
        tag.put("nicknames", nicks);
        CompoundTag roleTag = new CompoundTag();
        roles.forEach((uuid, ids) -> {
            ListTag list = new ListTag();
            ids.forEach(id -> list.add(StringTag.valueOf(id)));
            roleTag.put(uuid.toString(), list);
        });
        tag.put("roles", roleTag);
        return tag;
    }
}
