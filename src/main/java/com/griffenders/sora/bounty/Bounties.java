package com.griffenders.sora.bounty;

import com.griffenders.sora.Announcements;
import com.griffenders.sora.Sora;
import com.griffenders.sora.challenge.DailyChallenge.Challenge;
import com.griffenders.sora.config.SoraConfig;
import com.griffenders.sora.player.Names;
import com.griffenders.sora.progress.ServerProgress;
import com.griffenders.sora.text.Lang;
import com.griffenders.sora.text.Msg;
import com.griffenders.sora.text.Texts;
import com.griffenders.sora.util.JsonConfig;
import com.griffenders.sora.util.Rewards;
import com.griffenders.sora.util.Weekdays;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stat;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.stream.Collectors;

/**
 * A few contracts for the whole week, bigger than the daily challenge. Each player can fill
 * every contract once, from where their statistics stood when they first logged in that week.
 */
@EventBusSubscriber(modid = Sora.MOD_ID)
public final class Bounties {
    private static final int CHECK_EVERY_TICKS = 100;

    public static class Settings {
        public String day = "MONDAY";
        public int contracts = 3;
        public int rewardRolls = 2;
        public int rewardXpLevels = 10;
        /** Run for each rewarded player, {player} being their name. */
        public List<String> rewardCommands = List.of();
        public List<Rewards.Entry> rewards = Rewards.rare();
        public List<Challenge> pool = List.of(
                new Challenge("undead", "minecraft.killed:minecraft.zombie", 150, "Kill 150 zombies", "Abattre 150 zombies"),
                new Challenge("archers", "minecraft.killed:minecraft.skeleton", 150, "Kill 150 skeletons", "Abattre 150 squelettes"),
                new Challenge("endermen", "minecraft.killed:minecraft.enderman", 30, "Kill 30 endermen", "Abattre 30 endermen"),
                new Challenge("witches", "minecraft.killed:minecraft.witch", 10, "Kill 10 witches", "Abattre 10 sorcières"),
                new Challenge("blazes", "minecraft.killed:minecraft.blaze", 40, "Kill 40 blazes", "Abattre 40 blazes"),
                new Challenge("miner", "minecraft.mined:minecraft.deepslate", 1500, "Mine 1500 deepslate", "Miner 1500 blocs d'ardoise des abîmes"),
                new Challenge("diamonds", "minecraft.mined:minecraft.deepslate_diamond_ore", 8, "Mine 8 deepslate diamond ores", "Miner 8 minerais de diamant des abîmes"),
                new Challenge("logger", "minecraft.mined:minecraft.spruce_log", 256, "Chop 256 spruce logs", "Couper 256 bûches de sapin"),
                new Challenge("angler", "minecraft.custom:minecraft.fish_caught", 60, "Catch 60 fish", "Pêcher 60 poissons"),
                new Challenge("explorer", "minecraft.custom:minecraft.walk_one_cm", 3_000_000, "Walk 30 km", "Marcher 30 km"),
                new Challenge("sailor", "minecraft.custom:minecraft.boat_one_cm", 1_000_000, "Sail 10 km by boat", "Naviguer 10 km en bateau"),
                new Challenge("rancher", "minecraft.custom:minecraft.animals_bred", 40, "Breed 40 animals", "Faire naître 40 animaux"),
                new Challenge("merchant", "minecraft.custom:minecraft.traded_with_villager", 40, "Trade 40 times with villagers", "Commercer 40 fois avec des villageois"),
                new Challenge("enchanter", "minecraft.custom:minecraft.enchant_item", 15, "Enchant 15 items", "Enchanter 15 objets"));
    }

    private static Settings settings = new Settings();

    private Bounties() {
    }

    public static void reload() {
        settings = JsonConfig.load("bounties.json", Settings.class, Settings::new);
    }

    private static LocalDate weekStart() {
        return LocalDate.now().with(TemporalAdjusters.previousOrSame(Weekdays.parse(settings.day, DayOfWeek.MONDAY)));
    }

    private static Optional<Challenge> contract(String id) {
        return settings.pool.stream().filter(c -> id.equals(c.id) && c.isValid()).findFirst();
    }

    public static List<Challenge> current(MinecraftServer server) {
        BountyData data = BountyData.get(server);
        if (!weekStart().toString().equals(data.week)) {
            return List.of();
        }
        return data.contracts.stream().map(Bounties::contract).flatMap(Optional::stream).toList();
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % CHECK_EVERY_TICKS != 0 || !SoraConfig.BOUNTIES_ENABLED.get() || server.getPlayerCount() == 0) {
            return;
        }
        try {
            if (!weekStart().toString().equals(BountyData.get(server).week)) {
                draw(server);
            }
            check(server);
        } catch (RuntimeException e) {
            Sora.LOGGER.error("Sora bounties", e);
        }
    }

    /** Draws a new set of contracts, avoiding last week's when the pool is big enough. */
    public static void draw(MinecraftServer server) {
        BountyData data = BountyData.get(server);
        List<Challenge> pool = new ArrayList<>(settings.pool.stream().filter(Challenge::isValid).toList());
        if (pool.size() - data.contracts.size() >= settings.contracts) {
            pool.removeIf(c -> data.contracts.contains(c.id));
        }
        Collections.shuffle(pool, new Random(server.overworld().getRandom().nextLong()));
        List<Challenge> picked = pool.subList(0, Math.min(Math.max(settings.contracts, 0), pool.size()));
        data.newWeek(weekStart().toString(), picked.stream().map(c -> c.id).toList());
        if (picked.isEmpty()) {
            return;
        }
        Announcements.post(server, new Msg("sora.bounty.new", "count", picked.size()), new Msg("sora.discord.bounty_new",
                "contracts", Msg.localized(lang -> picked.stream().map(c -> c.name(lang)).collect(Collectors.joining(", ")))));
    }

    private static void check(MinecraftServer server) {
        BountyData data = BountyData.get(server);
        List<Challenge> contracts = current(server);
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            Map<String, Integer> baselines = data.baselines.computeIfAbsent(player.getUUID(), u -> new HashMap<>());
            for (Challenge contract : contracts) {
                Stat<?> stat = contract.stat().orElseThrow();
                Integer baseline = baselines.get(contract.id);
                if (baseline == null) {
                    baselines.put(contract.id, player.getStats().getValue(stat));
                    data.setDirty();
                } else if (!data.isDone(player.getUUID(), contract.id)
                        && player.getStats().getValue(stat) - baseline >= contract.goal) {
                    complete(server, data, player, contract);
                }
            }
        }
    }

    private static void complete(MinecraftServer server, BountyData data, ServerPlayer player, Challenge contract) {
        data.done.computeIfAbsent(player.getUUID(), u -> new HashSet<>()).add(contract.id);
        data.setDirty();
        String name = Names.of(player);
        Object contractName = Msg.localized(contract::name);
        Announcements.post(server,
                new Msg("sora.bounty.done", "player", name, "contract", contractName),
                new Msg("sora.discord.bounty_done", "player", name, "contract", contractName), player);
        ServerProgress.add(player.server, ServerProgress.points().bounty);
        Rewards.grant(player, Rewards.roll(settings.rewards, settings.rewardRolls, player.getRandom()), settings.rewardXpLevels, settings.rewardCommands);
    }

    private static int percent(ServerPlayer player, BountyData data, Challenge contract) {
        Integer baseline = data.baselines.getOrDefault(player.getUUID(), Map.of()).get(contract.id);
        if (baseline == null) {
            return 0;
        }
        int value = player.getStats().getValue(contract.stat().orElseThrow()) - baseline;
        return (int) Math.min(100, value * 100L / contract.goal);
    }

    public record Progress(String name, int percent, boolean done) {
    }

    /** Each contract of the week with how far the player is, for the /bounty menu. */
    public static List<Progress> progress(ServerPlayer player) {
        String lang = Lang.of(player);
        BountyData data = BountyData.get(player.server);
        return current(player.server).stream()
                .map(c -> data.isDone(player.getUUID(), c.id)
                        ? new Progress(c.name(lang), 100, true)
                        : new Progress(c.name(lang), percent(player, data, c), false))
                .toList();
    }

    public static long millisLeft() {
        return Duration.between(LocalDateTime.now(), weekStart().plusWeeks(1).atStartOfDay()).toMillis();
    }

    /** The contracts with the player's progress, for /bounty. Empty when there are none. */
    public static List<Component> status(ServerPlayer player) {
        String lang = Lang.of(player);
        List<Challenge> contracts = SoraConfig.BOUNTIES_ENABLED.get() ? current(player.server) : List.of();
        if (contracts.isEmpty()) {
            return List.of();
        }
        BountyData data = BountyData.get(player.server);
        LocalDateTime reset = weekStart().plusWeeks(1).atStartOfDay();
        List<Component> lines = new ArrayList<>();
        lines.add(Texts.prefixed(lang, "sora.bounty.header",
                "time", Texts.duration(lang, Duration.between(LocalDateTime.now(), reset).toMillis())));
        for (Challenge contract : contracts) {
            lines.add(data.isDone(player.getUUID(), contract.id)
                    ? Texts.tr(lang, "sora.bounty.line_done", "contract", contract.name(lang))
                    : Texts.tr(lang, "sora.bounty.line", "contract", contract.name(lang), "percent", percent(player, data, contract)));
        }
        return lines;
    }

    public static void tell(ServerPlayer player) {
        if (!SoraConfig.BOUNTIES_ENABLED.get()) {
            return;
        }
        BountyData data = BountyData.get(player.server);
        long left = current(player.server).stream().filter(c -> !data.isDone(player.getUUID(), c.id)).count();
        if (left > 0) {
            player.sendSystemMessage(Texts.tr(player, "sora.bounty.reminder", "count", left));
        }
    }
}
