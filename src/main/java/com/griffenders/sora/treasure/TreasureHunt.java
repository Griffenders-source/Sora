package com.griffenders.sora.treasure;

import com.griffenders.sora.Announcements;
import com.griffenders.sora.Sora;
import com.griffenders.sora.config.SoraConfig;
import com.griffenders.sora.discord.DiscordRelay;
import com.griffenders.sora.event.EventsData;
import com.griffenders.sora.text.Lang;
import com.griffenders.sora.text.Msg;
import com.griffenders.sora.text.Texts;
import com.griffenders.sora.util.JsonConfig;
import com.griffenders.sora.util.Places;
import com.griffenders.sora.util.Rewards;
import com.griffenders.sora.util.Weekdays;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.TimeUnit;

/**
 * A chest hidden somewhere each week. The clues get more precise every few days:
 * a direction, then a zone, then the exact spot.
 */
@EventBusSubscriber(modid = Sora.MOD_ID)
public final class TreasureHunt {
    private static final int CHECK_EVERY_TICKS = 200;
    private static final int PLACE_ATTEMPTS_PER_CHECK = 4;
    private static final double FOUND_RADIUS = 24;
    // each attempt can generate a dozen chunks far from everyone: on an ocean seed, don't retry too often
    private static final long RETRY_AFTER_MS = TimeUnit.HOURS.toMillis(1);

    public static class Settings {
        public String newHuntDay = "MONDAY";
        public int minDistance = 500;
        public int maxDistance = 2000;
        public int daysBetweenClues = 2;
        public int zoneRadius = 80;
        public int roughDistanceStep = 100;
        public List<Rewards.Roll> loot = List.of(
                new Rewards.Roll(2, Rewards.legendary()),
                new Rewards.Roll(3, Rewards.rare()),
                new Rewards.Roll(1, List.of(new Rewards.Entry("minecraft:diamond", 6))));
    }

    private static Settings settings = new Settings();
    private static long nextAttempt;

    private TreasureHunt() {
    }

    public static void reload() {
        settings = JsonConfig.load("treasure.json", Settings.class, Settings::new);
    }

    private static String currentWeek() {
        DayOfWeek day = Weekdays.parse(settings.newHuntDay, DayOfWeek.MONDAY);
        return LocalDate.now().with(TemporalAdjusters.previousOrSame(day)).toString();
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % CHECK_EVERY_TICKS != 0 || !SoraConfig.TREASURE_ENABLED.get() || server.getPlayerCount() == 0) {
            return;
        }
        try {
            tick(server);
        } catch (RuntimeException e) {
            Sora.LOGGER.error("Sora treasure", e);
        }
    }

    private static void tick(MinecraftServer server) {
        EventsData data = EventsData.get(server);
        if (!currentWeek().equals(data.treasureWeek)) {
            closeLastWeek(server, data);
            if (System.currentTimeMillis() >= nextAttempt) {
                hide(server, data);
            }
            return;
        }
        if (data.treasurePos == null || !data.treasureFoundBy.isEmpty()) {
            return;
        }
        updateClue(server, data);
        checkFound(server, data);
    }

    private static void closeLastWeek(MinecraftServer server, EventsData data) {
        if (data.treasurePos != null && data.treasureFoundBy.isEmpty()) {
            Places.removeChest(server.overworld(), data.treasurePos);
            BlockPos p = data.treasurePos;
            DiscordRelay.event(new Msg("sora.discord.treasure_lost", "x", p.getX(), "y", p.getY(), "z", p.getZ()).plain(DiscordRelay.lang()));
        }
        data.treasurePos = null;
        data.treasureZone = null;
        data.setDirty();
    }

    /** Places this week's chest. Can fail when there is ocean everywhere. */
    private static void hide(MinecraftServer server, EventsData data) {
        ServerLevel level = server.overworld();
        RandomSource random = level.getRandom();
        BlockPos spawn = level.getSharedSpawnPos();
        for (int attempt = 0; attempt < PLACE_ATTEMPTS_PER_CHECK; attempt++) {
            double angle = random.nextDouble() * Math.PI * 2;
            int distance = settings.minDistance + random.nextInt(Math.max(1, settings.maxDistance - settings.minDistance + 1));
            int x = spawn.getX() + (int) (Math.cos(angle) * distance);
            int z = spawn.getZ() + (int) (Math.sin(angle) * distance);
            Optional<BlockPos> pos = Places.dryGroundNear(level, x, z, 48, 3, random);
            if (pos.isEmpty()) {
                continue;
            }
            List<ItemStack> items = Rewards.roll(settings.loot, random);
            Component name = Component.literal(Lang.get(Lang.server(), "sora.treasure.chest"));
            if (items.isEmpty() || !Places.placeChest(level, pos.get(), name, items)) {
                continue;
            }
            data.treasureWeek = currentWeek();
            data.treasurePos = pos.get();
            data.treasureZone = null;
            data.treasureStartedAt = System.currentTimeMillis();
            data.treasureClue = 1;
            data.treasureStacks = items.size();
            data.treasureFoundBy = "";
            data.setDirty();
            Sora.LOGGER.info("Treasure of the week hidden at {}", pos.get().toShortString());
            Msg clue = clue(server, data);
            Announcements.post(server, new Msg("sora.treasure.new", "clue", clue), new Msg("sora.discord.treasure_new", "clue", clue));
            return;
        }
        nextAttempt = System.currentTimeMillis() + RETRY_AFTER_MS;
        Sora.LOGGER.debug("No spot found for the treasure, next try in an hour");
    }

    private static int clueLevel(EventsData data) {
        long days = TimeUnit.MILLISECONDS.toDays(System.currentTimeMillis() - data.treasureStartedAt);
        int step = Math.max(1, settings.daysBetweenClues);
        return days >= step * 2L ? 3 : days >= step ? 2 : 1;
    }

    private static void updateClue(MinecraftServer server, EventsData data) {
        int level = clueLevel(data);
        if (level == data.treasureClue) {
            return;
        }
        data.treasureClue = level;
        if (level == 2) {
            RandomSource random = server.overworld().getRandom();
            int r = settings.zoneRadius;
            data.treasureZone = data.treasurePos.offset(random.nextInt(r * 2 + 1) - r, 0, random.nextInt(r * 2 + 1) - r);
        }
        data.setDirty();
        Msg clue = clue(server, data);
        Announcements.post(server, new Msg("sora.treasure.new_clue", "clue", clue), new Msg("sora.discord.treasure_clue", "clue", clue));
    }

    static Msg clue(MinecraftServer server, EventsData data) {
        BlockPos p = data.treasurePos;
        if (data.treasureClue >= 3) {
            return new Msg("sora.treasure.clue3", "x", p.getX(), "y", p.getY(), "z", p.getZ());
        }
        if (data.treasureClue == 2 && data.treasureZone != null) {
            return new Msg("sora.treasure.clue2", "radius", settings.zoneRadius, "x", data.treasureZone.getX(), "z", data.treasureZone.getZ());
        }
        BlockPos spawn = server.overworld().getSharedSpawnPos();
        return new Msg("sora.treasure.clue1",
                "direction", new Msg("sora.direction." + Places.direction(spawn, p)),
                "distance", Places.roughDistance(spawn, p, settings.roughDistanceStep));
    }

    private static void checkFound(MinecraftServer server, EventsData data) {
        ServerLevel level = server.overworld();
        BlockPos pos = data.treasurePos;
        // only look at the chest when someone is right there: it means the chunk is loaded anyway
        Optional<ServerPlayer> finder = Places.nearestPlayer(level, pos, FOUND_RADIUS);
        if (finder.isEmpty() || Places.stacksIn(level, pos) >= data.treasureStacks) {
            return;
        }
        ServerPlayer player = finder.get();
        data.treasureFoundBy = player.getGameProfile().getName();
        data.weekTreasures.merge(player.getUUID(), 1, Integer::sum);
        int total = data.treasuresTotal.merge(player.getUUID(), 1, Integer::sum);
        data.setDirty();
        Announcements.post(server, new Msg("sora.treasure.found", "player", data.treasureFoundBy),
                new Msg("sora.discord.treasure_found", "player", data.treasureFoundBy, "total", total), player);
    }

    @Nullable
    public static Component status(MinecraftServer server, String lang) {
        EventsData data = EventsData.get(server);
        if (data.treasurePos == null || !currentWeek().equals(data.treasureWeek)) {
            return null;
        }
        if (!data.treasureFoundBy.isEmpty()) {
            return Texts.tr(lang, "sora.treasure.already_found", "player", data.treasureFoundBy);
        }
        return Texts.tr(lang, "sora.treasure.current", "clue", clue(server, data).in(lang));
    }

    public static void tell(ServerPlayer player) {
        if (!SoraConfig.TREASURE_ENABLED.get()) {
            return;
        }
        Component status = status(player.server, Lang.of(player));
        if (status != null) {
            player.sendSystemMessage(status);
        }
    }

    public static void reroll(MinecraftServer server) {
        EventsData data = EventsData.get(server);
        if (data.treasurePos != null && data.treasureFoundBy.isEmpty()) {
            Places.removeChest(server.overworld(), data.treasurePos);
        }
        data.treasurePos = null;
        data.treasureWeek = "";
        data.setDirty();
        hide(server, data);
    }
}
