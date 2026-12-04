package com.griffenders.sora.stats;

import com.griffenders.sora.compat.FtbQuests;
import com.griffenders.sora.text.Texts;
import net.minecraft.server.MinecraftServer;

import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.ToLongBiFunction;

/** What players can be ranked on, for /leaderboard and the boards. */
public enum Ranking {
    PLAYTIME("playtime", StatsTracker::playtime),
    DEATHS("deaths", (uuid, stats) -> stats.deaths()),
    ADVANCEMENTS("advancements", (uuid, stats) -> stats.advancements()),
    SESSIONS("sessions", (uuid, stats) -> stats.sessions()),
    QUESTS("quests", (uuid, stats) -> stats.quests());

    public record Line(String name, long value) {
    }

    public final String id;
    private final ToLongBiFunction<UUID, PlayerStats> value;

    Ranking(String id, ToLongBiFunction<UUID, PlayerStats> value) {
        this.id = id;
        this.value = value;
    }

    private static final String[] RANK_COLORS = {"&6", "&f", "&c"};

    public static List<Ranking> available() {
        return Arrays.stream(values()).filter(r -> r != QUESTS || FtbQuests.loaded()).toList();
    }

    public List<Line> top(MinecraftServer server, int count) {
        return StatsData.get(server).all().entrySet().stream()
                .map(e -> new Line(e.getValue().name(), value.applyAsLong(e.getKey(), e.getValue())))
                .sorted(Comparator.comparingLong(Line::value).reversed())
                .limit(count)
                .toList();
    }

    public String format(String lang, long value) {
        return this == PLAYTIME ? Texts.duration(lang, value) : String.valueOf(value);
    }

    public String key() {
        return "sora.leaderboard." + id;
    }

    public static String rankColor(int index) {
        return index < RANK_COLORS.length ? RANK_COLORS[index] : "&7";
    }

    /** Also finds the rankings left out of {@link #available()}, so an existing board keeps working. */
    public static Optional<Ranking> byId(String id) {
        return Arrays.stream(values()).filter(r -> r.id.equals(id)).findFirst();
    }
}
