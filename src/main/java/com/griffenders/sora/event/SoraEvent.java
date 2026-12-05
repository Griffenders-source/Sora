package com.griffenders.sora.event;

import com.griffenders.sora.text.Msg;
import com.griffenders.sora.util.JsonConfig;
import com.griffenders.sora.util.Mods;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ChunkPos;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.List;
import java.util.function.Supplier;

/**
 * One kind of event. Only one runs at a time, so an event keeps the state of its current
 * run in its own fields, reset in {@link #start}.
 */
public abstract class SoraEvent<S extends SoraEvent.Settings> {
    // unlike a forced chunk, a ticket is not saved: a crash can't leave the chunk loaded for good
    private static final TicketType<ChunkPos> TICKET = TicketType.create("sora_event", Comparator.comparingLong(ChunkPos::toLong));
    private static final int TICKET_DISTANCE = 2;

    public static class Settings {
        public boolean enabled = true;
        /** Chance to be picked compared to the other events. 0 = never picked at random. */
        public int weight = 10;
        public int durationMinutes = 30;
        /** Players online needed for the event to start. */
        public int minPlayers = 1;
        /** Age of the world in game days, so hard events don't show up on a fresh server. */
        public int minWorldDays = 0;
        /** Level the server must have reached with its players, see progress.json. */
        public int minServerLevel = 0;
        /** Mod ids: without all of them installed, the event never starts. */
        public List<String> requiredMods = List.of();
        /** Run by the console when the event starts and when it ends. */
        public List<String> startCommands = List.of();
        public List<String> endCommands = List.of();
        /** Run for each player rewarded by the event, {player} being their name. */
        public List<String> rewardCommands = List.of();
    }

    private final String id;
    private final Class<S> type;
    private final Supplier<S> defaults;
    protected S settings;
    @Nullable
    protected BlockPos location;
    int elapsed;
    @Nullable
    private ChunkPos loadedChunk;

    protected SoraEvent(String id, Class<S> type, Supplier<S> defaults) {
        this.id = id;
        this.type = type;
        this.defaults = defaults;
        this.settings = defaults.get();
    }

    public final String id() {
        return id;
    }

    public final S settings() {
        return settings;
    }

    public void reload() {
        settings = JsonConfig.load(file(), type, defaults);
    }

    protected String file() {
        return "events/" + id + ".json";
    }

    public final List<String> missingMods() {
        return Mods.missing(settings.requiredMods);
    }

    public Msg name() {
        return new Msg("sora.event." + id + ".name");
    }

    public Msg intro() {
        return new Msg("sora.event." + id + ".intro");
    }

    public abstract BossEvent.BossBarColor color();

    /** Starts only at dusk, ends at dawn. */
    public boolean nightOnly() {
        return false;
    }

    /** No announcement, no boss bar: players only notice that something is off. */
    public boolean silent() {
        return false;
    }

    /** Never picked at random, the event starts on its own schedule. */
    public boolean scheduled() {
        return false;
    }

    @Nullable
    public BlockPos location() {
        return location;
    }

    protected final int elapsedSeconds() {
        return elapsed;
    }

    /** True on the first second of the run, then every {@code seconds}. */
    protected final boolean every(int seconds) {
        return elapsed % seconds == 0;
    }

    /** Keeps the chunk at pos loaded until the run ends. */
    protected final void keepLoaded(ServerLevel level, BlockPos pos) {
        loadedChunk = new ChunkPos(pos);
        level.getChunkSource().addRegionTicket(TICKET, loadedChunk, TICKET_DISTANCE, loadedChunk);
    }

    final void releaseChunk(ServerLevel level) {
        if (loadedChunk != null) {
            level.getChunkSource().removeRegionTicket(TICKET, loadedChunk, TICKET_DISTANCE, loadedChunk);
            loadedChunk = null;
        }
    }

    /**
     * Prepares the run. The returned message is added to the announcement.
     *
     * @throws CannotStart when the event can't happen right now (nobody in the overworld...)
     */
    public Msg start(MinecraftServer server) throws CannotStart {
        return Msg.NONE;
    }

    /** Called every second while the event runs. */
    public void tick(MinecraftServer server) {
    }

    /** Called every game tick while the event runs, for what has to move smoothly. */
    public void gameTick(MinecraftServer server) {
    }

    /** Ends the run and cleans up. The returned message is the result shown to everyone. */
    public Msg stop(MinecraftServer server) {
        return Msg.NONE;
    }

    public void onKill(ServerPlayer killer, LivingEntity victim) {
    }

    public void onFish(ServerPlayer player, int caught) {
    }

    // the reason is a short id, shown to admins as sora.event.refused.<reason>
    public static final class CannotStart extends Exception {
        public CannotStart(String reason) {
            super(reason, null, false, false);
        }

        public Msg reason() {
            return new Msg("sora.event.refused." + getMessage());
        }
    }
}
