package com.griffenders.sora.event;

import com.griffenders.sora.Sora;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Blocks put in the overworld by the running event. Unless placed for good, they go back to
 * what was there once the event ends, or at the next start if the server went down first.
 * Only air and plants are ever replaced, so nothing anyone built can be lost.
 */
public final class WorldChanges {
    // no neighbour updates: half a tall plant must not pop when the other half is covered
    private static final int FLAGS = Block.UPDATE_CLIENTS;
    private static final Set<String> warned = new HashSet<>();

    private WorldChanges() {
    }

    public static boolean isFree(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.is(BlockTags.REPLACEABLE) && state.getFluidState().isEmpty();
    }

    public static boolean place(ServerLevel level, BlockPos pos, BlockState state, boolean temporary) {
        if (!isFree(level, pos)) {
            return false;
        }
        BlockState before = level.getBlockState(pos);
        level.setBlock(pos, state, FLAGS);
        if (temporary) {
            EventsData data = EventsData.get(level.getServer());
            data.placedBlocks.add(new EventsData.PlacedBlock(pos.immutable(), before, state));
            data.setDirty();
        }
        return true;
    }

    /** Puts back what was there, except where a player has put something else since. */
    public static void undo(MinecraftServer server) {
        EventsData data = EventsData.get(server);
        if (data.placedBlocks.isEmpty()) {
            return;
        }
        ServerLevel level = server.overworld();
        List<EventsData.PlacedBlock> blocks = data.placedBlocks;
        for (int i = blocks.size() - 1; i >= 0; i--) {
            EventsData.PlacedBlock block = blocks.get(i);
            BlockState now = level.getBlockState(block.pos());
            if (now == block.after() || now.isAir()) {
                level.setBlock(block.pos(), block.before(), FLAGS);
            }
        }
        blocks.clear();
        data.setDirty();
    }

    /** The default state of each block id, unknown ones skipped with a warning naming the file. */
    public static List<BlockState> blocks(List<String> ids, String file) {
        return ids.stream()
                .map(id -> {
                    ResourceLocation location = ResourceLocation.tryParse(id);
                    Block block = location == null ? null : BuiltInRegistries.BLOCK.getOptional(location).orElse(null);
                    if (block == null && warned.add(id)) {
                        Sora.LOGGER.warn("{}: unknown block '{}', skipped", file, id);
                    }
                    return block == null ? null : block.defaultBlockState();
                })
                .filter(Objects::nonNull)
                .toList();
    }

    public static BlockState pick(List<BlockState> states, RandomSource random) {
        return states.get(random.nextInt(states.size()));
    }
}
