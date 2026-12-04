package com.griffenders.sora.board;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class BoardsData extends SavedData {
    private static final String FILE = "sora_boards";

    static final class Board {
        final String dimension;
        final Vec3 pos;
        final String ranking;
        UUID entity;

        Board(String dimension, Vec3 pos, String ranking, UUID entity) {
            this.dimension = dimension;
            this.pos = pos;
            this.ranking = ranking;
            this.entity = entity;
        }
    }

    final List<Board> boards = new ArrayList<>();

    static BoardsData get(MinecraftServer server) {
        return server.overworld().getDataStorage()
                .computeIfAbsent(new SavedData.Factory<>(BoardsData::new, BoardsData::load), FILE);
    }

    boolean isBoard(UUID entity) {
        return boards.stream().anyMatch(b -> b.entity.equals(entity));
    }

    private static BoardsData load(CompoundTag tag, HolderLookup.Provider registries) {
        BoardsData d = new BoardsData();
        for (Tag t : tag.getList("boards", Tag.TAG_COMPOUND)) {
            CompoundTag b = (CompoundTag) t;
            d.boards.add(new Board(b.getString("dimension"), new Vec3(b.getDouble("x"), b.getDouble("y"), b.getDouble("z")),
                    b.getString("ranking"), b.getUUID("entity")));
        }
        return d;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (Board board : boards) {
            CompoundTag b = new CompoundTag();
            b.putString("dimension", board.dimension);
            b.putDouble("x", board.pos.x);
            b.putDouble("y", board.pos.y);
            b.putDouble("z", board.pos.z);
            b.putString("ranking", board.ranking);
            b.putUUID("entity", board.entity);
            list.add(b);
        }
        tag.put("boards", list);
        return tag;
    }
}
