package com.griffenders.sora.event;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

/** Everything about events, the daily challenge and the treasure that must survive a restart. */
public final class EventsData extends SavedData {
    private static final String FILE = "sora_events";

    public long nextEventAt;
    public String weekendDone = "";
    public String weekendNotice = "";
    // a chest placed by the running event, removed at the next start if the server went down first
    public BlockPos eventChest;
    final List<PlacedBlock> placedBlocks = new ArrayList<>();

    public String challengeDay = "";
    public String challengeId = "";
    public final Map<UUID, Integer> challengeBaselines = new HashMap<>();
    public final Set<UUID> challengeDone = new HashSet<>();

    public String treasureWeek = "";
    public BlockPos treasurePos;
    public BlockPos treasureZone;
    public long treasureStartedAt;
    public int treasureClue;
    public int treasureStacks;
    public String treasureFoundBy = "";

    // weekly counters for the Sunday summary
    public int weekEvents;
    public final Map<UUID, Integer> weekChallenges = new HashMap<>();
    public final Map<UUID, Integer> weekTreasures = new HashMap<>();
    public final Map<UUID, Integer> treasuresTotal = new HashMap<>();

    record PlacedBlock(BlockPos pos, BlockState before, BlockState after) {
    }

    public static EventsData get(MinecraftServer server) {
        return server.overworld().getDataStorage()
                .computeIfAbsent(new SavedData.Factory<>(EventsData::new, EventsData::load), FILE);
    }

    private static EventsData load(CompoundTag tag, HolderLookup.Provider registries) {
        EventsData d = new EventsData();
        d.nextEventAt = tag.getLong("next_event_at");
        d.weekendDone = tag.getString("weekend_done");
        d.weekendNotice = tag.getString("weekend_notice");
        d.eventChest = NbtUtils.readBlockPos(tag, "event_chest").orElse(null);
        HolderGetter<Block> blocks = registries.lookupOrThrow(Registries.BLOCK);
        for (Tag t : tag.getList("placed_blocks", Tag.TAG_COMPOUND)) {
            CompoundTag b = (CompoundTag) t;
            d.placedBlocks.add(new PlacedBlock(BlockPos.of(b.getLong("pos")),
                    NbtUtils.readBlockState(blocks, b.getCompound("before")),
                    NbtUtils.readBlockState(blocks, b.getCompound("after"))));
        }

        d.challengeDay = tag.getString("challenge_day");
        d.challengeId = tag.getString("challenge_id");
        readCounts(tag.getCompound("challenge_baselines"), d.challengeBaselines);
        for (Tag uuid : tag.getList("challenge_done", Tag.TAG_STRING)) {
            parse(uuid.getAsString(), d.challengeDone::add);
        }

        d.treasureWeek = tag.getString("treasure_week");
        d.treasurePos = NbtUtils.readBlockPos(tag, "treasure_pos").orElse(null);
        d.treasureZone = NbtUtils.readBlockPos(tag, "treasure_zone").orElse(null);
        d.treasureStartedAt = tag.getLong("treasure_started_at");
        d.treasureClue = tag.getInt("treasure_clue");
        d.treasureStacks = tag.getInt("treasure_stacks");
        d.treasureFoundBy = tag.getString("treasure_found_by");

        d.weekEvents = tag.getInt("week_events");
        readCounts(tag.getCompound("week_challenges"), d.weekChallenges);
        readCounts(tag.getCompound("week_treasures"), d.weekTreasures);
        readCounts(tag.getCompound("treasures_total"), d.treasuresTotal);
        return d;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putLong("next_event_at", nextEventAt);
        tag.putString("weekend_done", weekendDone);
        tag.putString("weekend_notice", weekendNotice);
        if (eventChest != null) {
            tag.put("event_chest", NbtUtils.writeBlockPos(eventChest));
        }
        ListTag placed = new ListTag();
        for (PlacedBlock block : placedBlocks) {
            CompoundTag b = new CompoundTag();
            b.putLong("pos", block.pos().asLong());
            b.put("before", NbtUtils.writeBlockState(block.before()));
            b.put("after", NbtUtils.writeBlockState(block.after()));
            placed.add(b);
        }
        tag.put("placed_blocks", placed);

        tag.putString("challenge_day", challengeDay);
        tag.putString("challenge_id", challengeId);
        tag.put("challenge_baselines", writeCounts(challengeBaselines));
        ListTag done = new ListTag();
        challengeDone.forEach(uuid -> done.add(StringTag.valueOf(uuid.toString())));
        tag.put("challenge_done", done);

        tag.putString("treasure_week", treasureWeek);
        if (treasurePos != null) {
            tag.put("treasure_pos", NbtUtils.writeBlockPos(treasurePos));
        }
        if (treasureZone != null) {
            tag.put("treasure_zone", NbtUtils.writeBlockPos(treasureZone));
        }
        tag.putLong("treasure_started_at", treasureStartedAt);
        tag.putInt("treasure_clue", treasureClue);
        tag.putInt("treasure_stacks", treasureStacks);
        tag.putString("treasure_found_by", treasureFoundBy);

        tag.putInt("week_events", weekEvents);
        tag.put("week_challenges", writeCounts(weekChallenges));
        tag.put("week_treasures", writeCounts(weekTreasures));
        tag.put("treasures_total", writeCounts(treasuresTotal));
        return tag;
    }

    public void resetWeek() {
        weekEvents = 0;
        weekChallenges.clear();
        weekTreasures.clear();
        setDirty();
    }

    private static void readCounts(CompoundTag tag, Map<UUID, Integer> into) {
        for (String key : tag.getAllKeys()) {
            parse(key, uuid -> into.put(uuid, tag.getInt(key)));
        }
    }

    private static CompoundTag writeCounts(Map<UUID, Integer> counts) {
        CompoundTag tag = new CompoundTag();
        counts.forEach((uuid, n) -> tag.putInt(uuid.toString(), n));
        return tag;
    }

    private static void parse(String uuid, Consumer<UUID> then) {
        try {
            then.accept(UUID.fromString(uuid));
        } catch (IllegalArgumentException ignored) {
            // edited by hand
        }
    }
}
