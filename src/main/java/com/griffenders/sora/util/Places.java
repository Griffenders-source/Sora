package com.griffenders.sora.util;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

public final class Places {
    private Places() {
    }

    /**
     * The first free block above dry ground at x, z, under the trees if any, or nothing on
     * water and lava. Loads, or generates, the chunk.
     */
    public static Optional<BlockPos> dryGround(ServerLevel level, int x, int z) {
        level.getChunk(x >> 4, z >> 4);
        int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        // this height map stops on liquids too, so the block under it tells water from ground
        if (top <= level.getMinBuildHeight() + 4 || !level.getFluidState(new BlockPos(x, top - 1, z)).isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(new BlockPos(x, top, z));
    }

    /** Tries x, z first, then random spots up to {@code spread} blocks away. */
    public static Optional<BlockPos> dryGroundNear(ServerLevel level, int x, int z, int spread, int tries, RandomSource random) {
        for (int i = 0; i < tries; i++) {
            int dx = i == 0 ? 0 : random.nextInt(spread * 2 + 1) - spread;
            int dz = i == 0 ? 0 : random.nextInt(spread * 2 + 1) - spread;
            Optional<BlockPos> pos = dryGround(level, x + dx, z + dz);
            if (pos.isPresent()) {
                return pos;
            }
        }
        return Optional.empty();
    }

    /** Puts a filled chest at pos, only over air or plants: never instead of something built. */
    public static boolean placeChest(ServerLevel level, BlockPos pos, Component name, List<ItemStack> items) {
        if (!level.getBlockState(pos).is(BlockTags.REPLACEABLE)) {
            return false;
        }
        level.setBlockAndUpdate(pos, Blocks.CHEST.defaultBlockState());
        if (!(level.getBlockEntity(pos) instanceof ChestBlockEntity chest)) {
            return false;
        }
        CompoundTag tag = new CompoundTag();
        tag.putString("CustomName", Component.Serializer.toJson(name, level.registryAccess()));
        chest.loadCustomOnly(tag, level.registryAccess());
        // every other slot, it looks like a real stash rather than a crafting grid
        for (int i = 0; i < items.size() && i * 2 < chest.getContainerSize(); i++) {
            chest.setItem(i * 2, items.get(i).copy());
        }
        chest.setChanged();
        return true;
    }

    /** Stacks left in the chest, or -1 when there is no chest anymore. Loads the chunk. */
    public static int stacksIn(ServerLevel level, BlockPos pos) {
        if (!(level.getBlockEntity(pos) instanceof ChestBlockEntity chest)) {
            return -1;
        }
        int count = 0;
        for (int i = 0; i < chest.getContainerSize(); i++) {
            if (!chest.getItem(i).isEmpty()) {
                count++;
            }
        }
        return count;
    }

    public static void removeChest(ServerLevel level, BlockPos pos) {
        if (level.getBlockEntity(pos) instanceof ChestBlockEntity chest) {
            chest.clearContent();
            level.removeBlock(pos, false);
        }
    }

    /** Breaks the chest, letting what is still inside drop. */
    public static void spillChest(ServerLevel level, BlockPos pos) {
        if (level.getBlockEntity(pos) instanceof ChestBlockEntity) {
            level.destroyBlock(pos, false);
        }
    }

    /** 0 = east, then clockwise: 2 = south, 4 = west, 6 = north. Translated by sora.direction.N */
    public static int direction(BlockPos from, BlockPos to) {
        // +x is east and +z is south, so the angle already turns clockwise
        double angle = Math.toDegrees(Math.atan2(to.getZ() - from.getZ(), to.getX() - from.getX()));
        return (int) Math.round(((angle + 360) % 360) / 45) % 8;
    }

    /** Horizontal distance rounded to a multiple of {@code step}, for clues that should stay vague. */
    public static long roughDistance(BlockPos from, BlockPos to, int step) {
        step = Math.max(1, step);
        return Math.round(Math.hypot(to.getX() - from.getX(), to.getZ() - from.getZ()) / step) * step;
    }

    public static Optional<ServerPlayer> nearestPlayer(ServerLevel level, BlockPos pos, double radius) {
        return level.players().stream()
                .filter(p -> p.distanceToSqr(pos.getCenter()) <= radius * radius)
                .min(Comparator.comparingDouble(p -> p.distanceToSqr(pos.getCenter())));
    }
}
