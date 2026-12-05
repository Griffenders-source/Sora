package com.griffenders.sora.summary;

import com.griffenders.sora.Sora;
import com.griffenders.sora.compat.FtbQuests;
import com.griffenders.sora.config.SoraConfig;
import com.griffenders.sora.discord.DiscordRelay;
import com.griffenders.sora.event.EventsData;
import com.griffenders.sora.stats.PlayerStats;
import com.griffenders.sora.stats.StatsData;
import com.griffenders.sora.stats.StatsTracker;
import com.griffenders.sora.text.Lang;
import com.griffenders.sora.text.Msg;
import com.griffenders.sora.text.Texts;
import com.griffenders.sora.util.Weekdays;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.function.ToIntFunction;
import java.util.stream.Collectors;

/**
 * Once a week: who played, how much, and the player of the week. Everything is counted
 * from a snapshot of each player's stats taken when the previous summary went out.
 */
@EventBusSubscriber(modid = Sora.MOD_ID)
public final class WeeklySummary {
    private static final int CHECK_EVERY_TICKS = 20 * 60;
    private static final long SHOWN_ON_JOIN_FOR_MS = TimeUnit.DAYS.toMillis(7);
    private static final long MIN_PLAYTIME_MS = TimeUnit.MINUTES.toMillis(1);

    private record Week(UUID player, String name, long playtime, int deaths, int advancements, int quests, int challenges, int treasures) {
        double score() {
            return playtime / (double) TimeUnit.HOURS.toMillis(1) * SoraConfig.SCORE_HOUR.get()
                    + quests * SoraConfig.SCORE_QUEST.get()
                    + advancements * SoraConfig.SCORE_ADVANCEMENT.get()
                    + challenges * SoraConfig.SCORE_CHALLENGE.get()
                    + treasures * SoraConfig.SCORE_TREASURE.get();
        }
    }

    private WeeklySummary() {
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % CHECK_EVERY_TICKS != 0 || !SoraConfig.SUMMARY_ENABLED.get()) {
            return;
        }
        try {
            tick(server);
        } catch (RuntimeException e) {
            Sora.LOGGER.error("Sora weekly summary", e);
        }
    }

    private static void tick(MinecraftServer server) {
        SummaryData data = SummaryData.get(server);
        if (data.lastRun == 0) {
            // first start with Sora: the first week begins now
            takeSnapshot(server, data);
            data.lastRun = System.currentTimeMillis();
            data.setDirty();
            return;
        }
        // compared with the last time it was due, so a server that was down on Sunday evening catches up
        if (data.lastRun < lastDue()) {
            publish(server);
        }
    }

    private static long lastDue() {
        DayOfWeek day = Weekdays.parse(SoraConfig.SUMMARY_DAY.get(), DayOfWeek.SUNDAY);
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime due = now.with(TemporalAdjusters.previousOrSame(day))
                .truncatedTo(ChronoUnit.DAYS)
                .withHour(SoraConfig.SUMMARY_HOUR.get());
        if (due.isAfter(now)) {
            due = due.minusWeeks(1);
        }
        return due.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
    }

    private static void takeSnapshot(MinecraftServer server, SummaryData data) {
        data.snapshot.clear();
        StatsData.get(server).all().forEach((uuid, s) -> data.snapshot.put(uuid,
                new SummaryData.Snapshot(StatsTracker.playtime(uuid, s), s.deaths(), s.advancements(), s.quests())));
    }

    /** @return false when nobody played, in which case nothing is posted */
    public static boolean publish(MinecraftServer server) {
        SummaryData data = SummaryData.get(server);
        EventsData events = EventsData.get(server);
        List<Week> weeks = new ArrayList<>();
        for (Map.Entry<UUID, PlayerStats> entry : StatsData.get(server).all().entrySet()) {
            UUID uuid = entry.getKey();
            PlayerStats s = entry.getValue();
            SummaryData.Snapshot before = data.snapshot.getOrDefault(uuid, SummaryData.Snapshot.EMPTY);
            long playtime = StatsTracker.playtime(uuid, s) - before.playtime();
            if (playtime < MIN_PLAYTIME_MS) {
                continue;
            }
            weeks.add(new Week(uuid, s.name(), playtime,
                    s.deaths() - before.deaths(),
                    s.advancements() - before.advancements(),
                    Math.max(0, s.quests() - before.quests()),
                    events.weekChallenges.getOrDefault(uuid, 0),
                    events.weekTreasures.getOrDefault(uuid, 0)));
        }

        data.last = weeks.isEmpty() ? new CompoundTag() : summarize(weeks, events);
        data.lastRun = System.currentTimeMillis();
        data.seen.clear();
        takeSnapshot(server, data);
        events.resetWeek();
        data.setDirty();

        if (weeks.isEmpty()) {
            Sora.LOGGER.info("Nobody played this week, no summary");
            return false;
        }
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            show(player, data.last);
            data.seen.add(player.getUUID());
        }
        String lang = DiscordRelay.lang();
        DiscordRelay.summary(Texts.plain(Lang.get(lang, "sora.summary.title")),
                lines(data.last, lang).stream().map(m -> m.plain(lang)).collect(Collectors.joining("\n")));
        Tournament.award(server, weeks.stream()
                .map(w -> new Tournament.Entry(w.player(), w.name(), w.playtime(), w.score()))
                .toList());
        return true;
    }

    private static CompoundTag summarize(List<Week> weeks, EventsData events) {
        CompoundTag s = new CompoundTag();
        s.putInt("players", weeks.size());
        s.putLong("playtime", weeks.stream().mapToLong(Week::playtime).sum());
        s.putInt("events", events.weekEvents);
        s.putInt("challenges", weeks.stream().mapToInt(Week::challenges).sum());
        if (FtbQuests.loaded()) {
            s.putInt("quests", weeks.stream().mapToInt(Week::quests).sum());
        }
        if (SoraConfig.TREASURE_ENABLED.get()) {
            s.putString("treasure", weeks.stream().filter(w -> w.treasures() > 0).map(Week::name).collect(Collectors.joining(", ")));
        }
        Week best = weeks.stream().max(Comparator.comparingDouble(Week::score)).orElseThrow();
        s.putString("best", best.name());
        s.putLong("best_playtime", best.playtime());
        putTop(s, "most_quests", weeks, Week::quests);
        putTop(s, "most_deaths", weeks, Week::deaths);
        return s;
    }

    private static void putTop(CompoundTag s, String key, List<Week> weeks, ToIntFunction<Week> value) {
        weeks.stream().max(Comparator.comparingInt(value)).filter(w -> value.applyAsInt(w) > 0).ifPresent(w -> {
            s.putString(key, w.name());
            s.putInt(key + "_count", value.applyAsInt(w));
        });
    }

    private static List<Msg> lines(CompoundTag s, String lang) {
        List<Msg> lines = new ArrayList<>();
        lines.add(new Msg("sora.summary.players", "players", s.getInt("players"),
                "playtime", Texts.duration(lang, s.getLong("playtime"))));
        lines.add(new Msg("sora.summary.events", "events", s.getInt("events"), "challenges", s.getInt("challenges")));
        if (s.contains("quests")) {
            lines.add(new Msg("sora.summary.quests", "quests", s.getInt("quests")));
        }
        if (s.contains("treasure")) {
            lines.add(s.getString("treasure").isEmpty()
                    ? new Msg("sora.summary.treasure_lost")
                    : new Msg("sora.summary.treasure", "players", s.getString("treasure")));
        }
        lines.add(new Msg("sora.summary.best", "player", s.getString("best"),
                "playtime", Texts.duration(lang, s.getLong("best_playtime"))));
        if (s.contains("most_quests")) {
            lines.add(new Msg("sora.summary.most_quests", "player", s.getString("most_quests"), "count", s.getInt("most_quests_count")));
        }
        if (s.contains("most_deaths")) {
            lines.add(new Msg("sora.summary.most_deaths", "player", s.getString("most_deaths"), "count", s.getInt("most_deaths_count")));
        }
        return lines;
    }

    private static void show(ServerPlayer player, CompoundTag summary) {
        String lang = Lang.of(player);
        player.sendSystemMessage(Texts.tr(lang, "sora.summary.title"));
        for (Msg line : lines(summary, lang)) {
            player.sendSystemMessage(line.in(lang));
        }
    }

    public static void tell(ServerPlayer player) {
        if (!SoraConfig.SUMMARY_ENABLED.get() || !SoraConfig.SUMMARY_ON_JOIN.get()) {
            return;
        }
        SummaryData data = SummaryData.get(player.server);
        if (data.last.isEmpty() || data.seen.contains(player.getUUID())
                || System.currentTimeMillis() - data.lastRun > SHOWN_ON_JOIN_FOR_MS) {
            return;
        }
        show(player, data.last);
        data.seen.add(player.getUUID());
        data.setDirty();
    }

    /** For /summary: false when there is nothing to show yet. */
    public static boolean showLast(ServerPlayer player) {
        CompoundTag last = SummaryData.get(player.server).last;
        if (last.isEmpty()) {
            return false;
        }
        show(player, last);
        return true;
    }
}
