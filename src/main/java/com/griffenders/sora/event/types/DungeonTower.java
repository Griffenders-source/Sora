package com.griffenders.sora.event.types;

import com.griffenders.sora.event.WorldChanges;
import com.griffenders.sora.util.Places;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;
import java.util.Optional;

/**
 * The ruined tower around the Cursed Dungeon chest: a square keep with a door, arrow slits,
 * a ladder up to a roof with battlements. Built only where it fits in air and plants.
 */
final class DungeonTower {
    private static final int SITE_TRIES = 24;
    private static final int SITE_SPREAD = 32;
    /** How far below its floor the ground may drop, filled with a foundation. */
    private static final int MAX_FOUNDATION = 4;
    private static final String FILE = "cursed_dungeon.json";

    /** First free block inside, in the middle: where the chest goes. */
    final BlockPos inside;
    /** First free block on the roof, in the middle. */
    final BlockPos roof;
    final int radius;

    private DungeonTower(BlockPos inside, BlockPos roof, int radius) {
        this.inside = inside;
        this.roof = roof;
        this.radius = radius;
    }

    /** Looks for a flat enough spot around x, z and builds there. Empty when none fits. */
    static Optional<DungeonTower> build(ServerLevel level, int x, int z, CursedDungeon.Tower settings, RandomSource random) {
        List<BlockState> walls = WorldChanges.blocks(settings.wallBlocks, FILE);
        List<BlockState> floors = WorldChanges.blocks(settings.floorBlocks, FILE);
        if (walls.isEmpty() || floors.isEmpty()) {
            return Optional.empty();
        }
        int radius = Mth.clamp(settings.radius, 2, 8);
        int height = Mth.clamp(settings.height, 5, 30);
        for (int i = 0; i < SITE_TRIES; i++) {
            int cx = x + (i == 0 ? 0 : random.nextInt(SITE_SPREAD * 2 + 1) - SITE_SPREAD);
            int cz = z + (i == 0 ? 0 : random.nextInt(SITE_SPREAD * 2 + 1) - SITE_SPREAD);
            int[][] ground = new int[radius * 2 + 1][radius * 2 + 1];
            Optional<Integer> floor = site(level, cx, cz, radius, height, ground);
            if (floor.isPresent()) {
                return Optional.of(build(level, new BlockPos(cx, floor.get(), cz), radius, height, ground,
                        walls, floors, settings.removeAfter, random));
            }
        }
        return Optional.empty();
    }

    /** The height of the floor if the tower fits at cx, cz, filling ground with each column's ground level. */
    private static Optional<Integer> site(ServerLevel level, int cx, int cz, int radius, int height, int[][] ground) {
        int highest = Integer.MIN_VALUE;
        int lowest = Integer.MAX_VALUE;
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                Optional<BlockPos> top = Places.dryGround(level, cx + dx, cz + dz);
                if (top.isEmpty()) {
                    return Optional.empty();
                }
                int y = top.get().getY();
                ground[dx + radius][dz + radius] = y;
                highest = Math.max(highest, y);
                lowest = Math.min(lowest, y);
            }
        }
        if (highest - lowest > MAX_FOUNDATION) {
            return Optional.empty();
        }
        // a few blocks of headroom over the battlements for the guards up there
        int top = highest + height + 4;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                for (int y = ground[dx + radius][dz + radius]; y <= top; y++) {
                    if (!WorldChanges.isFree(level, pos.set(cx + dx, y, cz + dz))) {
                        return Optional.empty();
                    }
                }
            }
        }
        return Optional.of(highest);
    }

    private static DungeonTower build(ServerLevel level, BlockPos center, int radius, int height, int[][] ground,
                                      List<BlockState> walls, List<BlockState> floors, boolean temporary, RandomSource random) {
        int floorY = center.getY();
        int roofY = floorY + height + 1;
        int slitY = floorY + Math.max(3, height / 2);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                int x = center.getX() + dx;
                int z = center.getZ() + dz;
                boolean wall = Math.abs(dx) == radius || Math.abs(dz) == radius;
                boolean middle = dx == 0 || dz == 0;
                for (int y = ground[dx + radius][dz + radius]; y <= floorY; y++) {
                    WorldChanges.place(level, pos.set(x, y, z), WorldChanges.pick(floors, random), temporary);
                }
                if (wall) {
                    for (int y = floorY + 1; y <= floorY + height; y++) {
                        boolean door = dx == 0 && dz == radius && y <= floorY + 2;
                        boolean slit = middle && (y == slitY || y == slitY + 1);
                        if (!door && !slit) {
                            WorldChanges.place(level, pos.set(x, y, z), WorldChanges.pick(walls, random), temporary);
                        }
                    }
                }
                boolean ladderHole = dx == 0 && dz == -radius + 1;
                if (!ladderHole) {
                    WorldChanges.place(level, pos.set(x, roofY, z), WorldChanges.pick(floors, random), temporary);
                }
                if (wall && (dx + dz) % 2 == 0) {
                    WorldChanges.place(level, pos.set(x, roofY + 1, z), WorldChanges.pick(walls, random), temporary);
                }
            }
        }
        // against the north wall, facing in, and through the hole in the roof
        BlockState ladder = Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.SOUTH);
        for (int y = floorY + 1; y <= roofY; y++) {
            WorldChanges.place(level, pos.set(center.getX(), y, center.getZ() - radius + 1), ladder, temporary);
        }
        return new DungeonTower(center.above(), new BlockPos(center.getX(), roofY + 1, center.getZ()), radius);
    }
}
