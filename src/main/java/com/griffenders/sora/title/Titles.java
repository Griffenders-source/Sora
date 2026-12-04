package com.griffenders.sora.title;

import com.griffenders.sora.Sora;
import com.griffenders.sora.compat.FtbQuests;
import com.griffenders.sora.config.SoraConfig;
import com.griffenders.sora.discord.DiscordRelay;
import com.griffenders.sora.stats.PlayerStats;
import com.griffenders.sora.stats.StatsData;
import com.griffenders.sora.stats.StatsTracker;
import com.griffenders.sora.text.Lang;
import com.griffenders.sora.text.Msg;
import com.griffenders.sora.text.Texts;
import com.griffenders.sora.util.JsonConfig;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * Titles shown before the player's name. They go through NeoForge's name events rather
 * than scoreboard teams, which other mods like to use for themselves.
 */
@EventBusSubscriber(modid = Sora.MOD_ID)
public final class Titles {
    private static final int CHECK_EVERY_TICKS = 20 * 30;

    /** Every field that is set must be met; leave the others out. */
    public static class Condition {
        public Integer playtimeHours;
        public Integer advancements;
        /** Number of FTB quests completed. */
        public Integer quests;
        /** Id of one FTB quest that must be completed. */
        public String quest;

        public Condition() {
        }

        static Condition hours(int hours) {
            Condition c = new Condition();
            c.playtimeHours = hours;
            return c;
        }

        static Condition advancements(int count) {
            Condition c = new Condition();
            c.advancements = count;
            return c;
        }
    }

    public static class Tier {
        public String id;
        public Map<String, String> name;
        /** Any one of these is enough. Empty: everyone gets it. */
        public List<Condition> unlock = List.of();

        public Tier() {
        }

        Tier(String id, String english, String french, Condition... unlock) {
            this.id = id;
            this.name = Lang.texts(english, french);
            this.unlock = List.of(unlock);
        }

        public String name(String lang) {
            return Lang.pick(name, lang, id);
        }
    }

    public static class Settings {
        /** {title} is replaced by the tier name. */
        public String prefix = "&8[{title}&8] ";
        /** From the lowest to the highest. */
        public List<Tier> tiers = List.of(
                new Tier("newcomer", "&7Newcomer", "&7Nouveau"),
                new Tier("adventurer", "&aAdventurer", "&aAventurier", Condition.hours(5), Condition.advancements(15)),
                new Tier("explorer", "&2Explorer", "&2Explorateur", Condition.hours(15), Condition.advancements(35)),
                new Tier("veteran", "&bVeteran", "&bVétéran", Condition.hours(40), Condition.advancements(60)),
                new Tier("hero", "&9Hero", "&9Héros", Condition.hours(80), Condition.advancements(85)),
                new Tier("champion", "&5Champion", "&5Champion", Condition.hours(150), Condition.advancements(110)),
                new Tier("legend", "&6Legend", "&6Légende", Condition.hours(300)));
    }

    private static Settings settings = new Settings();

    private Titles() {
    }

    public static void reload() {
        settings = JsonConfig.load("titles.json", Settings.class, Settings::new);
    }

    public static boolean enabled() {
        return SoraConfig.TITLES_ENABLED.get();
    }

    public static List<Tier> tiers() {
        return settings.tiers;
    }

    public static int indexOf(String id) {
        for (int i = 0; i < settings.tiers.size(); i++) {
            if (id.equals(settings.tiers.get(i).id)) {
                return i;
            }
        }
        return -1;
    }

    @Nullable
    public static Tier held(PlayerStats stats) {
        int i = indexOf(stats.title());
        return i >= 0 ? settings.tiers.get(i) : null;
    }

    private static boolean met(Condition c, ServerPlayer player, PlayerStats stats) {
        return (c.playtimeHours == null || StatsTracker.playtime(player.getUUID(), stats) >= TimeUnit.HOURS.toMillis(c.playtimeHours))
                && (c.advancements == null || stats.advancements() >= c.advancements)
                && (c.quests == null || stats.quests() >= c.quests)
                && (c.quest == null || FtbQuests.isCompleted(player, c.quest));
    }

    private static int reached(ServerPlayer player, PlayerStats stats) {
        int best = -1;
        for (int i = 0; i < settings.tiers.size(); i++) {
            Tier tier = settings.tiers.get(i);
            if (tier.id != null && (tier.unlock.isEmpty() || tier.unlock.stream().anyMatch(c -> met(c, player, stats)))) {
                best = i;
            }
        }
        return best;
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (enabled() && event.getEntity() instanceof ServerPlayer player) {
            update(player, false);
        }
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % CHECK_EVERY_TICKS != 0 || !enabled()) {
            return;
        }
        try {
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                update(player, true);
            }
        } catch (RuntimeException e) {
            Sora.LOGGER.error("Sora titles", e);
        }
    }

    /** Titles only go up: once earned, a title stays even if the conditions change later. */
    private static void update(ServerPlayer player, boolean announce) {
        StatsData data = StatsData.get(player.server);
        PlayerStats stats = data.get(player.getUUID()).orElse(null);
        if (stats == null) {
            return;
        }
        int quests = FtbQuests.completed(player);
        if (quests >= 0 && quests != stats.quests()) {
            stats.setQuests(quests);
            data.setDirty();
        }
        int held = indexOf(stats.title());
        int reached = reached(player, stats);
        if (reached <= held) {
            return;
        }
        Tier tier = settings.tiers.get(reached);
        stats.setTitle(tier.id);
        data.setDirty();
        refresh(player);

        // the first title comes quietly, or everyone would be announced the day Sora is installed
        if (held < 0 || !announce || !SoraConfig.TITLES_ANNOUNCE.get()) {
            return;
        }
        String name = player.getGameProfile().getName();
        Object title = Msg.localized(tier::name);
        Texts.broadcast(player.server, new Msg("sora.title.promoted", "player", name, "title", title)::in);
        DiscordRelay.title(new Msg("sora.discord.title", "player", name, "title", title).plain(DiscordRelay.lang()), player);
    }

    private static void refresh(ServerPlayer player) {
        player.refreshDisplayName();
        player.refreshTabListName();
    }

    public static void refreshAll(MinecraftServer server) {
        server.getPlayerList().getPlayers().forEach(Titles::refresh);
    }

    private static Optional<MutableComponent> prefix(ServerPlayer player) {
        if (!enabled()) {
            return Optional.empty();
        }
        // everyone sees the same name, so only the server language can be used here
        return StatsData.get(player.server).get(player.getUUID())
                .map(Titles::held)
                .map(tier -> Texts.format(settings.prefix, "title", Texts.format(tier.name(Lang.server()))).copy());
    }

    @SubscribeEvent
    static void onNameFormat(PlayerEvent.NameFormat event) {
        if (SoraConfig.TITLES_IN_CHAT.get() && event.getEntity() instanceof ServerPlayer player) {
            prefix(player).ifPresent(prefix -> event.setDisplayname(prefix.append(event.getDisplayname())));
        }
    }

    @SubscribeEvent
    static void onTabListName(PlayerEvent.TabListNameFormat event) {
        if (SoraConfig.TITLES_IN_TAB.get() && event.getEntity() instanceof ServerPlayer player) {
            Component name = event.getDisplayName() != null
                    ? event.getDisplayName()
                    : Component.literal(player.getGameProfile().getName());
            prefix(player).ifPresent(prefix -> event.setDisplayName(prefix.append(name)));
        }
    }

    /** "15 h played or 35 advancements", for /rank. */
    public static String describe(Tier tier, String lang) {
        return tier.unlock.stream()
                .map(c -> describe(c, lang))
                .collect(Collectors.joining(Lang.get(lang, "sora.rank.or")));
    }

    private static String describe(Condition c, String lang) {
        List<String> parts = new ArrayList<>();
        if (c.playtimeHours != null) {
            parts.add(Texts.plain(Lang.get(lang, "sora.rank.condition.hours"), "hours", c.playtimeHours));
        }
        if (c.advancements != null) {
            parts.add(Texts.plain(Lang.get(lang, "sora.rank.condition.advancements"), "count", c.advancements));
        }
        if (c.quests != null) {
            parts.add(Texts.plain(Lang.get(lang, "sora.rank.condition.quests"), "count", c.quests));
        }
        if (c.quest != null) {
            String title = FtbQuests.questTitle(c.quest).map(Component::getString).orElse(c.quest);
            parts.add(Texts.plain(Lang.get(lang, "sora.rank.condition.quest"), "quest", title));
        }
        return String.join(Lang.get(lang, "sora.rank.and"), parts);
    }
}
