package com.griffenders.sora.challenge;

import com.griffenders.sora.Announcements;
import com.griffenders.sora.Sora;
import com.griffenders.sora.config.SoraConfig;
import com.griffenders.sora.discord.DiscordRelay;
import com.griffenders.sora.event.EventsData;
import com.griffenders.sora.player.Names;
import com.griffenders.sora.progress.ServerProgress;
import com.griffenders.sora.stats.StatsTracker;
import com.griffenders.sora.text.Lang;
import com.griffenders.sora.text.Msg;
import com.griffenders.sora.text.Texts;
import com.griffenders.sora.util.JsonConfig;
import com.griffenders.sora.util.Rewards;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stat;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * One goal per day, based on vanilla statistics: anything the game already counts (kills,
 * blocks mined, distance walked...) can be a challenge, with no tracking of our own.
 */
@EventBusSubscriber(modid = Sora.MOD_ID)
public final class DailyChallenge {
    private static final int CHECK_EVERY_TICKS = 100;

    public static class Challenge {
        public String id;
        /** Statistic name as used by /scoreboard, e.g. minecraft.killed:minecraft.zombie */
        public String stat;
        public int goal;
        public Map<String, String> name;

        public Challenge() {
        }

        public Challenge(String id, String stat, int goal, String english, String french) {
            this.id = id;
            this.stat = stat;
            this.goal = goal;
            this.name = Lang.texts(english, french);
        }

        public String name(String lang) {
            return Lang.pick(name, lang, id);
        }

        public Optional<Stat<?>> stat() {
            return StatsTracker.vanillaStat(stat);
        }

        public boolean isValid() {
            return id != null && goal > 0 && stat().isPresent();
        }
    }

    public static class Settings {
        public int rewardRolls = 2;
        public int rewardXpLevels = 5;
        /** Run for each rewarded player, {player} being their name. */
        public List<String> rewardCommands = List.of();
        public List<Rewards.Entry> rewards = Rewards.good();
        public List<Challenge> challenges = List.of(
                new Challenge("skeletons", "minecraft.killed:minecraft.skeleton", 40, "Kill 40 skeletons", "Abattre 40 squelettes"),
                new Challenge("zombies", "minecraft.killed:minecraft.zombie", 40, "Kill 40 zombies", "Abattre 40 zombies"),
                new Challenge("spiders", "minecraft.killed:minecraft.spider", 25, "Kill 25 spiders", "Abattre 25 araignées"),
                new Challenge("creepers", "minecraft.killed:minecraft.creeper", 15, "Kill 15 creepers", "Abattre 15 creepers"),
                new Challenge("fishing", "minecraft.custom:minecraft.fish_caught", 15, "Catch 15 fish", "Pêcher 15 poissons"),
                new Challenge("stone", "minecraft.mined:minecraft.stone", 300, "Mine 300 stone", "Miner 300 blocs de pierre"),
                new Challenge("deepslate", "minecraft.mined:minecraft.deepslate", 200, "Mine 200 deepslate", "Miner 200 blocs d'ardoise des abîmes"),
                new Challenge("wheat", "minecraft.mined:minecraft.wheat", 64, "Harvest 64 wheat", "Récolter 64 blés"),
                new Challenge("oak", "minecraft.mined:minecraft.oak_log", 64, "Chop 64 oak logs", "Couper 64 bûches de chêne"),
                new Challenge("walk", "minecraft.custom:minecraft.walk_one_cm", 500_000, "Walk 5 km", "Marcher 5 km"),
                new Challenge("breeding", "minecraft.custom:minecraft.animals_bred", 10, "Breed 10 animals", "Faire naître 10 animaux"),
                new Challenge("trading", "minecraft.custom:minecraft.traded_with_villager", 8, "Trade 8 times with villagers", "Commercer 8 fois avec des villageois"),
                new Challenge("monsters", "minecraft.custom:minecraft.mob_kills", 60, "Kill 60 monsters", "Abattre 60 monstres"));
    }

    private static Settings settings = new Settings();

    private DailyChallenge() {
    }

    public static void reload() {
        settings = JsonConfig.load("challenges.json", Settings.class, Settings::new);
    }

    @Nullable
    public static Challenge today(MinecraftServer server) {
        EventsData data = EventsData.get(server);
        if (!LocalDate.now().toString().equals(data.challengeDay)) {
            return null;
        }
        return settings.challenges.stream().filter(c -> data.challengeId.equals(c.id)).findFirst().orElse(null);
    }

    public static int progress(ServerPlayer player, Challenge challenge) {
        EventsData data = EventsData.get(player.server);
        Integer baseline = data.challengeBaselines.get(player.getUUID());
        return challenge.stat().map(s -> player.getStats().getValue(s) - (baseline != null ? baseline : 0)).orElse(0);
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % CHECK_EVERY_TICKS != 0 || !SoraConfig.CHALLENGE_ENABLED.get() || server.getPlayerCount() == 0) {
            return;
        }
        try {
            Challenge challenge = today(server);
            if (challenge == null) {
                challenge = pickNew(server);
            }
            if (challenge != null) {
                check(server, challenge);
            }
        } catch (RuntimeException e) {
            Sora.LOGGER.error("Sora daily challenge", e);
        }
    }

    @Nullable
    private static Challenge pickNew(MinecraftServer server) {
        EventsData data = EventsData.get(server);
        List<Challenge> pool = new ArrayList<>(settings.challenges.stream()
                .filter(Challenge::isValid)
                .toList());
        if (pool.size() > 1) {
            pool.removeIf(c -> c.id.equals(data.challengeId));
        }
        if (pool.isEmpty()) {
            return null;
        }
        Challenge challenge = pool.get(server.overworld().getRandom().nextInt(pool.size()));
        data.challengeDay = LocalDate.now().toString();
        data.challengeId = challenge.id;
        data.challengeBaselines.clear();
        data.challengeDone.clear();
        data.setDirty();

        DiscordRelay.event(new Msg("sora.discord.challenge_new", "challenge", Msg.localized(challenge::name)).plain(DiscordRelay.lang()));
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            tell(player);
        }
        return challenge;
    }

    private static void check(MinecraftServer server, Challenge challenge) {
        EventsData data = EventsData.get(server);
        Stat<?> stat = challenge.stat().orElse(null);
        if (stat == null) {
            return;
        }
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            // the count starts the first time we see the player today
            if (!data.challengeBaselines.containsKey(player.getUUID())) {
                data.challengeBaselines.put(player.getUUID(), player.getStats().getValue(stat));
                data.setDirty();
                continue;
            }
            if (data.challengeDone.contains(player.getUUID()) || progress(player, challenge) < challenge.goal) {
                continue;
            }
            data.challengeDone.add(player.getUUID());
            data.weekChallenges.merge(player.getUUID(), 1, Integer::sum);
            data.setDirty();

            String name = Names.of(player);
            Announcements.post(server, new Msg("sora.challenge.done", "player", name),
                    new Msg("sora.discord.challenge_done", "player", name, "challenge", Msg.localized(challenge::name)), player);
            ServerProgress.add(player.server, ServerProgress.points().challenge);
            Rewards.grant(player, Rewards.roll(settings.rewards, settings.rewardRolls, player.getRandom()), settings.rewardXpLevels, settings.rewardCommands);
        }
    }

    public static void tell(ServerPlayer player) {
        if (!SoraConfig.CHALLENGE_ENABLED.get()) {
            return;
        }
        Challenge challenge = today(player.server);
        if (challenge == null) {
            return;
        }
        boolean done = EventsData.get(player.server).challengeDone.contains(player.getUUID());
        player.sendSystemMessage(Texts.tr(player, done ? "sora.challenge.today_done" : "sora.challenge.today",
                "challenge", challenge.name(Lang.of(player))));
    }

    public static void reroll(MinecraftServer server) {
        EventsData data = EventsData.get(server);
        data.challengeDay = "";
        data.setDirty();
        pickNew(server);
    }
}
