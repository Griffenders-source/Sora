package com.griffenders.sora.hunt;

import com.griffenders.sora.Announcements;
import com.griffenders.sora.Sora;
import com.griffenders.sora.config.SoraConfig;
import com.griffenders.sora.player.Names;
import com.griffenders.sora.text.Lang;
import com.griffenders.sora.text.Msg;
import com.griffenders.sora.text.Texts;
import com.griffenders.sora.util.JsonConfig;
import com.griffenders.sora.util.Places;
import com.griffenders.sora.util.Rewards;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.Filterable;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.TimeUnit;

/**
 * A treasure hunt in several chests: each one holds a book pointing to the next, and the last
 * one the big loot. The route is either drawn at random or written by the admins.
 */
@EventBusSubscriber(modid = Sora.MOD_ID)
public final class Hunt {
    private static final int CHECK_EVERY_TICKS = 100;
    private static final double FOUND_RADIUS = 16;
    private static final int SPOT_TRIES = 6;
    // drawing a route generates chunks far out: after a failed automatic start, wait before trying again
    private static final long RETRY_AFTER_MS = TimeUnit.HOURS.toMillis(1);

    public static class Step {
        public int x;
        public int y;
        public int z;
        /** Riddle leading to this chest. Empty: a direction and a distance, like random routes. */
        public Map<String, String> clue = Map.of();

        public Step() {
        }
    }

    public static class Settings {
        /** Starts a hunt by itself every N days. 0: only with /sora hunt start. */
        public int everyDays = 0;
        public int maxDays = 7;
        public int steps = 4;
        public int firstStepMin = 300;
        public int firstStepMax = 1000;
        public int stepMin = 100;
        public int stepMax = 300;
        public int roughDistanceStep = 25;
        /** A written route replaces the random one when it is not empty. */
        public List<Step> route = List.of();
        public List<Rewards.Roll> stepLoot = List.of(new Rewards.Roll(2, Rewards.good()));
        public List<Rewards.Roll> finalLoot = List.of(
                new Rewards.Roll(3, Rewards.legendary()),
                new Rewards.Roll(2, Rewards.rare()));
        public Map<String, String> bookAuthor = Lang.texts("An old explorer", "Un vieil explorateur");
    }

    private static Settings settings = new Settings();
    private static long nextAutoStart;

    private Hunt() {
    }

    public static void reload() {
        settings = JsonConfig.load("hunt.json", Settings.class, Settings::new);
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % CHECK_EVERY_TICKS != 0 || !SoraConfig.HUNT_ENABLED.get()) {
            return;
        }
        try {
            tick(server);
        } catch (RuntimeException e) {
            Sora.LOGGER.error("Sora hunt", e);
        }
    }

    private static void tick(MinecraftServer server) {
        HuntData data = HuntData.get(server);
        long now = System.currentTimeMillis();
        if (!data.active) {
            if (settings.everyDays > 0 && server.getPlayerCount() > 0 && now >= nextAutoStart
                    && now - data.endedAt >= TimeUnit.DAYS.toMillis(settings.everyDays) && !start(server)) {
                nextAutoStart = now + RETRY_AFTER_MS;
            }
            return;
        }
        if (now - data.startedAt >= maxDuration()) {
            expire(server, data);
            return;
        }
        checkFound(server, data);
    }

    private static long maxDuration() {
        return TimeUnit.DAYS.toMillis(Math.max(1, settings.maxDays));
    }

    /** @return false when no route could be drawn, e.g. the world around spawn is all ocean */
    public static boolean start(MinecraftServer server) {
        HuntData data = HuntData.get(server);
        if (data.active) {
            stop(server);
        }
        List<BlockPos> route = settings.route.isEmpty() ? drawRoute(server.overworld()) : writtenRoute();
        if (route.isEmpty()) {
            Sora.LOGGER.warn("No route found for the treasure hunt");
            return false;
        }
        data.route.clear();
        data.route.addAll(route);
        data.step = 0;
        data.startedAt = System.currentTimeMillis();
        if (!placeStep(server, data)) {
            return false;
        }
        data.active = true;
        data.setDirty();
        Sora.LOGGER.info("Treasure hunt started, {} steps, first chest at {}", route.size(), route.getFirst().toShortString());
        Object firstClue = Msg.localized(lang -> clue(server, data, 0, lang));
        Announcements.post(server,
                new Msg("sora.hunt.started", "steps", route.size(), "clue", firstClue),
                new Msg("sora.discord.hunt_started", "steps", route.size(), "clue", firstClue));
        return true;
    }

    public static boolean stop(MinecraftServer server) {
        HuntData data = HuntData.get(server);
        if (!data.active) {
            return false;
        }
        Places.removeChest(server.overworld(), data.target());
        data.end();
        return true;
    }

    private static List<BlockPos> writtenRoute() {
        return settings.route.stream().map(s -> new BlockPos(s.x, s.y, s.z)).toList();
    }

    private static List<BlockPos> drawRoute(ServerLevel level) {
        RandomSource random = level.getRandom();
        List<BlockPos> route = new ArrayList<>();
        BlockPos from = level.getSharedSpawnPos();
        for (int i = 0; i < Math.max(1, settings.steps); i++) {
            int min = i == 0 ? settings.firstStepMin : settings.stepMin;
            int max = i == 0 ? settings.firstStepMax : settings.stepMax;
            Optional<BlockPos> next = Optional.empty();
            for (int attempt = 0; attempt < SPOT_TRIES && next.isEmpty(); attempt++) {
                double angle = random.nextDouble() * Math.PI * 2;
                int distance = min + random.nextInt(Math.max(1, max - min + 1));
                next = Places.dryGroundNear(level, from.getX() + (int) (Math.cos(angle) * distance),
                        from.getZ() + (int) (Math.sin(angle) * distance), 24, 3, random);
            }
            if (next.isEmpty()) {
                return List.of();
            }
            route.add(next.get());
            from = next.get();
        }
        return route;
    }

    /** Puts the chest of the current step, with the book leading to the next one. */
    private static boolean placeStep(MinecraftServer server, HuntData data) {
        ServerLevel level = server.overworld();
        BlockPos pos = data.target();
        String lang = Lang.server();
        List<ItemStack> items = new ArrayList<>();
        if (!data.isLastStep()) {
            items.add(book(server, data, lang));
        }
        items.addAll(Rewards.roll(data.isLastStep() ? settings.finalLoot : settings.stepLoot, level.getRandom()));
        Component name = Component.literal(Lang.get(lang, data.isLastStep() ? "sora.hunt.final_chest" : "sora.hunt.chest"));
        // a written route can point at a spot that got built over since: look just above
        for (int up = 0; up < 4; up++) {
            if (Places.placeChest(level, pos.above(up), name, items)) {
                data.route.set(data.step, pos.above(up));
                data.stacks = items.size();
                data.setDirty();
                return true;
            }
        }
        Sora.LOGGER.warn("Could not place the hunt chest at {}", pos.toShortString());
        return false;
    }

    private static ItemStack book(MinecraftServer server, HuntData data, String lang) {
        Component page = Texts.tr(lang, "sora.hunt.book_page",
                "step", data.step + 2, "steps", data.route.size(), "clue", clue(server, data, data.step + 1, lang));
        String title = Texts.plain(Lang.get(lang, "sora.hunt.book_title"), "step", data.step + 2);
        ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
        book.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(
                Filterable.passThrough(title.length() > 32 ? title.substring(0, 32) : title),
                Lang.pick(settings.bookAuthor, lang, "?"), 0, List.of(Filterable.passThrough(page)), true));
        return book;
    }

    /** The clue leading to the chest of the given step. */
    static Component clue(MinecraftServer server, HuntData data, int step, String lang) {
        if (step < settings.route.size()) {
            String written = Lang.pick(settings.route.get(step).clue, lang, "");
            if (!written.isEmpty()) {
                return Texts.format(written);
            }
        }
        BlockPos from = step == 0 ? server.overworld().getSharedSpawnPos() : data.route.get(step - 1);
        BlockPos to = data.route.get(step);
        return Texts.tr(lang, step == 0 ? "sora.hunt.clue_spawn" : "sora.hunt.clue",
                "direction", Lang.get(lang, "sora.direction." + Places.direction(from, to)),
                "distance", Places.roughDistance(from, to, settings.roughDistanceStep));
    }

    private static void checkFound(MinecraftServer server, HuntData data) {
        ServerLevel level = server.overworld();
        BlockPos pos = data.target();
        Optional<ServerPlayer> finder = Places.nearestPlayer(level, pos, FOUND_RADIUS);
        if (finder.isEmpty() || Places.stacksIn(level, pos) >= data.stacks) {
            return;
        }
        String name = Names.of(finder.get());
        int found = data.step + 1;
        int steps = data.route.size();
        if (data.isLastStep()) {
            data.end();
            Announcements.post(server, new Msg("sora.hunt.won", "player", name), new Msg("sora.discord.hunt_won", "player", name), finder.get());
            return;
        }
        data.step++;
        data.setDirty();
        if (!placeStep(server, data)) {
            // nothing sensible to point players to: better end it than leave them searching
            data.end();
            Texts.broadcast(server, lang -> Texts.prefixed(lang, "sora.hunt.broken"));
            return;
        }
        Texts.broadcast(server, lang -> Texts.prefixed(lang, "sora.hunt.step_found",
                "player", name, "step", found, "steps", steps));
    }

    private static void expire(MinecraftServer server, HuntData data) {
        Places.removeChest(server.overworld(), data.target());
        data.end();
        Announcements.post(server, new Msg("sora.hunt.expired"), new Msg("sora.discord.hunt_expired"));
    }

    @Nullable
    public static Component status(MinecraftServer server, String lang) {
        HuntData data = HuntData.get(server);
        if (!SoraConfig.HUNT_ENABLED.get() || !data.active) {
            return null;
        }
        long left = data.startedAt + maxDuration() - System.currentTimeMillis();
        return Texts.tr(lang, "sora.hunt.status",
                "step", data.step + 1, "steps", data.route.size(),
                "clue", clue(server, data, data.step, lang),
                "time", Texts.duration(lang, Math.max(0, left)));
    }

    public static void tell(ServerPlayer player) {
        Component status = status(player.server, Lang.of(player));
        if (status != null) {
            player.sendSystemMessage(status);
        }
    }
}
