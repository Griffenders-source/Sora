package com.griffenders.sora.goal;

import com.griffenders.sora.Announcements;
import com.griffenders.sora.Sora;
import com.griffenders.sora.config.SoraConfig;
import com.griffenders.sora.progress.ServerProgress;
import com.griffenders.sora.stats.PlayerStats;
import com.griffenders.sora.stats.StatsData;
import com.griffenders.sora.stats.StatsTracker;
import com.griffenders.sora.text.Lang;
import com.griffenders.sora.text.Msg;
import com.griffenders.sora.text.Texts;
import com.griffenders.sora.util.JsonConfig;
import com.griffenders.sora.util.Rewards;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stat;
import net.minecraft.tags.TagKey;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/**
 * One goal for the whole server at a time: bring items with /goal deposit, or add up a
 * vanilla statistic. Everyone who helped gets the reward.
 */
@EventBusSubscriber(modid = Sora.MOD_ID)
public final class CommunityGoals {
    private static final int CHECK_EVERY_TICKS = 100;
    private static final int[] MILESTONES = {25, 50, 75};
    private static final int BAR_LENGTH = 20;
    private static final int TOP_SHOWN = 3;
    static final String DELIVER = "deliver";

    public static class Goal {
        public String id;
        public Map<String, String> name;
        /** "deliver": items brought with /goal deposit. "stat": a vanilla statistic added up over every player. */
        public String type = DELIVER;
        /** For deliver goals: an item id, or #tag for a whole tag (#minecraft:logs). */
        public String item;
        /** For stat goals, as in challenges.json. */
        public String stat;
        public long target;
        /** Numbers are divided by this when shown: 100000 turns centimetres into kilometres. */
        public long scale = 1;
        public int durationDays = 7;

        public Goal() {
        }

        static Goal deliver(String id, String item, long target, String english, String french) {
            Goal g = new Goal();
            g.id = id;
            g.item = item;
            g.target = target;
            g.name = Lang.texts(english, french);
            return g;
        }

        static Goal stat(String id, String stat, long target, long scale, String english, String french) {
            Goal g = deliver(id, null, target, english, french);
            g.type = "stat";
            g.stat = stat;
            g.scale = scale;
            return g;
        }

        public String name(String lang) {
            return Lang.pick(name, lang, id);
        }

        public boolean delivers() {
            return DELIVER.equals(type);
        }

        Optional<Predicate<ItemStack>> item() {
            if (item == null) {
                return Optional.empty();
            }
            if (item.startsWith("#")) {
                ResourceLocation tag = ResourceLocation.tryParse(item.substring(1));
                return tag == null ? Optional.empty()
                        : Optional.of(stack -> stack.is(TagKey.create(Registries.ITEM, tag)));
            }
            ResourceLocation id = ResourceLocation.tryParse(item);
            Optional<Item> found = id == null ? Optional.empty() : BuiltInRegistries.ITEM.getOptional(id);
            return found.map(i -> stack -> stack.is(i));
        }

        boolean isValid() {
            return id != null && target > 0 && scale > 0 && (delivers() ? item().isPresent() : StatsTracker.vanillaStat(stat).isPresent());
        }
    }

    public static class Settings {
        public int pauseHours = 24;
        /** Smallest contribution that earns the reward, in the goal's own unit. */
        public long minContribution = 1;
        public List<Rewards.Roll> rewards = List.of(new Rewards.Roll(2, Rewards.rare()));
        public int rewardXpLevels = 10;
        /** Run for each rewarded player, {player} being their name. */
        public List<String> rewardCommands = List.of();
        public List<Goal> goals = List.of(
                Goal.deliver("granary", "minecraft:wheat", 3000, "Fill the granary: 3000 wheat", "Remplir le grenier : 3000 blés"),
                Goal.deliver("lumber", "#minecraft:logs", 3000, "Stock the lumber yard: 3000 logs", "Remplir la scierie : 3000 bûches"),
                Goal.deliver("forge", "minecraft:iron_ingot", 1000, "Feed the forge: 1000 iron ingots", "Nourrir la forge : 1000 lingots de fer"),
                Goal.stat("monsters", "minecraft.custom:minecraft.mob_kills", 3000, 1,
                        "Defeat 3000 monsters together", "Abattre 3000 monstres ensemble"),
                Goal.stat("fishing", "minecraft.custom:minecraft.fish_caught", 500, 1,
                        "Catch 500 fish together", "Pêcher 500 poissons ensemble"),
                Goal.stat("travel", "minecraft.custom:minecraft.walk_one_cm", 20_000_000, 100_000,
                        "Walk 200 km together", "Parcourir 200 km à pied ensemble"),
                Goal.stat("breeding", "minecraft.custom:minecraft.animals_bred", 300, 1,
                        "Breed 300 animals together", "Faire naître 300 animaux ensemble"));
    }

    private static Settings settings = new Settings();
    @Nullable
    private static ServerBossEvent bossBar;

    private CommunityGoals() {
    }

    public static void reload() {
        settings = JsonConfig.load("goals.json", Settings.class, Settings::new);
    }

    @SubscribeEvent
    static void onServerStopping(ServerStoppingEvent event) {
        hideBar();
    }

    public static boolean enabled() {
        return SoraConfig.GOALS_ENABLED.get();
    }

    @Nullable
    public static Goal current(MinecraftServer server) {
        String id = GoalsData.get(server).goalId;
        return settings.goals.stream().filter(g -> id.equals(g.id) && g.isValid()).findFirst().orElse(null);
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % CHECK_EVERY_TICKS != 0) {
            return;
        }
        try {
            tick(server);
        } catch (RuntimeException e) {
            Sora.LOGGER.error("Sora community goals", e);
        }
    }

    private static void tick(MinecraftServer server) {
        if (!enabled()) {
            hideBar();
            return;
        }
        GoalsData data = GoalsData.get(server);
        Goal goal = current(server);
        if (goal == null) {
            hideBar();
            if (!data.goalId.isEmpty()) {
                // removed from goals.json while running
                data.clear();
            }
            if (server.getPlayerCount() > 0 && System.currentTimeMillis() >= data.nextGoalAt) {
                start(server, data);
            }
            return;
        }
        if (System.currentTimeMillis() > data.startedAt + TimeUnit.DAYS.toMillis(goal.durationDays)) {
            fail(server, data, goal);
            return;
        }
        if (!goal.delivers()) {
            countStats(server, data, goal);
        }
        checkProgress(server, data, goal);
    }

    private static void start(MinecraftServer server, GoalsData data) {
        List<Goal> pool = new ArrayList<>(settings.goals.stream().filter(Goal::isValid).toList());
        if (pool.size() > 1) {
            pool.removeIf(g -> g.id.equals(data.lastGoalId));
        }
        if (pool.isEmpty()) {
            return;
        }
        Goal goal = pool.get(server.overworld().getRandom().nextInt(pool.size()));
        data.goalId = goal.id;
        data.startedAt = System.currentTimeMillis();
        data.milestone = 0;
        data.contributions.clear();
        data.baselines.clear();
        data.setDirty();

        Object name = Msg.localized(goal::name);
        Announcements.post(server,
                new Msg(goal.delivers() ? "sora.goal.new_deliver" : "sora.goal.new", "name", name, "days", goal.durationDays),
                new Msg("sora.discord.goal_new", "name", name, "days", goal.durationDays));
        updateBar(server, data, goal);
    }

    private static void countStats(MinecraftServer server, GoalsData data, Goal goal) {
        Stat<?> stat = StatsTracker.vanillaStat(goal.stat).orElse(null);
        if (stat == null) {
            return;
        }
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            int value = player.getStats().getValue(stat);
            Integer baseline = data.baselines.get(player.getUUID());
            if (baseline == null) {
                data.baselines.put(player.getUUID(), value);
                data.setDirty();
            } else if (value - baseline != data.contributions.getOrDefault(player.getUUID(), 0L)) {
                data.contributions.put(player.getUUID(), (long) (value - baseline));
                data.setDirty();
            }
        }
    }

    private static int percent(GoalsData data, Goal goal) {
        return (int) Math.min(100, data.progress() * 100 / goal.target);
    }

    private static void checkProgress(MinecraftServer server, GoalsData data, Goal goal) {
        if (data.progress() >= goal.target) {
            complete(server, data, goal);
            return;
        }
        int percent = percent(data, goal);
        int reached = 0;
        while (reached < MILESTONES.length && percent >= MILESTONES[reached]) {
            reached++;
        }
        // only the highest one, if several were passed at once
        if (reached > data.milestone) {
            data.milestone = reached;
            data.setDirty();
            int shown = MILESTONES[reached - 1];
            Texts.broadcast(server, lang -> Texts.prefixed(lang, "sora.goal.milestone",
                    "name", Texts.format(goal.name(lang)), "percent", shown));
        }
        updateBar(server, data, goal);
    }

    private static List<UUID> participants(GoalsData data, Goal goal) {
        long min = Math.max(1, settings.minContribution) * goal.scale;
        return data.contributions.entrySet().stream().filter(e -> e.getValue() >= min).map(Map.Entry::getKey).toList();
    }

    private static void complete(MinecraftServer server, GoalsData data, Goal goal) {
        ServerProgress.add(server, ServerProgress.points().goal);
        List<UUID> participants = participants(data, goal);
        for (UUID uuid : participants) {
            ServerPlayer player = server.getPlayerList().getPlayer(uuid);
            if (player != null) {
                reward(player);
            } else {
                data.pendingRewards.add(uuid);
            }
        }
        String top = top(server, data, goal);
        Object name = Msg.localized(goal::name);
        Announcements.post(server,
                new Msg("sora.goal.complete", "name", name, "players", participants.size(), "top", top),
                new Msg("sora.discord.goal_complete", "name", name, "players", participants.size(), "top", top));
        finish(server, data);
    }

    private static void fail(MinecraftServer server, GoalsData data, Goal goal) {
        int percent = percent(data, goal);
        Object name = Msg.localized(goal::name);
        Announcements.post(server,
                new Msg("sora.goal.failed", "name", name, "percent", percent),
                new Msg("sora.discord.goal_failed", "name", name, "percent", percent));
        finish(server, data);
    }

    private static void finish(MinecraftServer server, GoalsData data) {
        data.clear();
        data.nextGoalAt = System.currentTimeMillis() + TimeUnit.HOURS.toMillis(settings.pauseHours);
        data.setDirty();
        hideBar();
    }

    private static void reward(ServerPlayer player) {
        Rewards.grant(player, Rewards.roll(settings.rewards, player.getRandom()), settings.rewardXpLevels, settings.rewardCommands);
    }

    /** "Alex (120), Sam (80)": the biggest helpers so far. */
    private static String top(MinecraftServer server, GoalsData data, Goal goal) {
        StatsData stats = StatsData.get(server);
        return data.contributions.entrySet().stream()
                .filter(e -> e.getValue() > 0)
                .sorted(Map.Entry.<UUID, Long>comparingByValue(Comparator.reverseOrder()))
                .limit(TOP_SHOWN)
                .map(e -> stats.get(e.getKey()).map(PlayerStats::name).orElse("?") + " (" + e.getValue() / goal.scale + ")")
                .collect(Collectors.joining(", "));
    }

    private static void updateBar(MinecraftServer server, GoalsData data, Goal goal) {
        if (!SoraConfig.GOALS_BOSS_BAR.get()) {
            hideBar();
            return;
        }
        Component title = Texts.tr(Lang.server(), "sora.goal.bar", "name", Texts.format(goal.name(Lang.server())), "percent", percent(data, goal));
        if (bossBar == null) {
            bossBar = new ServerBossEvent(title, BossEvent.BossBarColor.GREEN, BossEvent.BossBarOverlay.NOTCHED_10);
            server.getPlayerList().getPlayers().forEach(bossBar::addPlayer);
        }
        bossBar.setName(title);
        bossBar.setProgress(Math.min(1f, (float) data.progress() / goal.target));
    }

    private static void hideBar() {
        if (bossBar != null) {
            bossBar.removeAllPlayers();
            bossBar = null;
        }
    }

    @SubscribeEvent
    static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        if (bossBar != null) {
            bossBar.addPlayer(player);
        }
        GoalsData data = GoalsData.get(player.server);
        if (data.pendingRewards.remove(player.getUUID())) {
            data.setDirty();
            Texts.send(player, "sora.goal.late_reward");
            reward(player);
        }
    }

    @SubscribeEvent
    static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (bossBar != null && event.getEntity() instanceof ServerPlayer player) {
            bossBar.removePlayer(player);
        }
    }

    /** Takes every matching item from the inventory, up to what the goal still needs. */
    public static int deposit(ServerPlayer player) {
        MinecraftServer server = player.server;
        Goal goal = current(server);
        if (goal == null || !goal.delivers()) {
            return -1;
        }
        Predicate<ItemStack> matches = goal.item().orElse(stack -> false);
        GoalsData data = GoalsData.get(server);
        long missing = goal.target - data.progress();
        Inventory inventory = player.getInventory();
        int taken = 0;
        for (int i = 0; i < inventory.getContainerSize() && taken < missing; i++) {
            ItemStack stack = inventory.getItem(i);
            if (!stack.isEmpty() && matches.test(stack)) {
                int n = (int) Math.min(stack.getCount(), missing - taken);
                stack.shrink(n);
                taken += n;
            }
        }
        if (taken > 0) {
            data.contributions.merge(player.getUUID(), (long) taken, Long::sum);
            data.setDirty();
            Texts.send(player, "sora.goal.deposited", "count", taken, "total", data.contributions.get(player.getUUID()));
            checkProgress(server, data, goal);
        }
        return taken;
    }

    public static List<Component> status(MinecraftServer server, String lang, @Nullable ServerPlayer player) {
        Goal goal = current(server);
        if (goal == null) {
            return List.of(Texts.tr(lang, "sora.goal.none"));
        }
        GoalsData data = GoalsData.get(server);
        int percent = percent(data, goal);
        int filled = percent * BAR_LENGTH / 100;
        String bar = "&a" + "|".repeat(filled) + "&8" + "|".repeat(BAR_LENGTH - filled);
        long left = Math.max(0, data.startedAt + TimeUnit.DAYS.toMillis(goal.durationDays) - System.currentTimeMillis());

        List<Component> lines = new ArrayList<>();
        lines.add(Texts.tr(lang, "sora.goal.status", "name", Texts.format(goal.name(lang)), "bar", bar, "percent", percent,
                "progress", data.progress() / goal.scale, "target", goal.target / goal.scale));
        lines.add(Texts.tr(lang, "sora.goal.time_left",
                "days", TimeUnit.MILLISECONDS.toDays(left), "hours", TimeUnit.MILLISECONDS.toHours(left) % 24));
        if (goal.delivers()) {
            lines.add(Texts.tr(lang, "sora.goal.how_deliver"));
        }
        if (player != null) {
            lines.add(Texts.tr(lang, "sora.goal.yours", "count", data.contributions.getOrDefault(player.getUUID(), 0L) / goal.scale));
        }
        String top = top(server, data, goal);
        if (!top.isEmpty()) {
            lines.add(Texts.tr(lang, "sora.goal.top", "players", top));
        }
        return lines;
    }

    public static void tell(ServerPlayer player) {
        Goal goal = enabled() ? current(player.server) : null;
        if (goal != null) {
            Texts.send(player, "sora.goal.today", "name", Texts.format(goal.name(Lang.of(player))),
                    "percent", percent(GoalsData.get(player.server), goal));
        }
    }

    /** For admins: drops the current goal without rewards and starts another one right away. */
    public static void next(MinecraftServer server) {
        GoalsData data = GoalsData.get(server);
        data.clear();
        hideBar();
        start(server, data);
    }

    public static void stop(MinecraftServer server) {
        finish(server, GoalsData.get(server));
    }
}
