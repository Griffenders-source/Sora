package com.griffenders.sora.command;

import com.griffenders.sora.Sora;
import com.griffenders.sora.config.SoraConfig;
import com.griffenders.sora.map.MapMarkers;
import com.griffenders.sora.monitor.TickMonitor;
import com.griffenders.sora.stats.BotImport;
import com.griffenders.sora.stats.PlayerStats;
import com.griffenders.sora.stats.Ranking;
import com.griffenders.sora.stats.StatsData;
import com.griffenders.sora.stats.StatsTracker;
import com.griffenders.sora.text.Lang;
import com.griffenders.sora.text.Texts;
import com.griffenders.sora.title.Titles;
import com.mojang.brigadier.Command;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.Style;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.nio.file.NoSuchFileException;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

@EventBusSubscriber(modid = Sora.MOD_ID)
public final class SoraCommands {
    private SoraCommands() {
    }

    @SubscribeEvent
    static void onRegisterCommands(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();

        if (SoraConfig.STATS_COMMAND.get()) {
            dispatcher.register(Commands.literal("stats")
                    .requires(src -> Permissions.has(src, Permissions.STATS))
                    .executes(ctx -> stats(ctx.getSource(), null))
                    .then(Commands.argument("player", StringArgumentType.word())
                            .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(knownNames(ctx), builder))
                            .executes(ctx -> stats(ctx.getSource(), StringArgumentType.getString(ctx, "player")))));
        }
        if (SoraConfig.LEADERBOARD_COMMAND.get()) {
            LiteralArgumentBuilder<CommandSourceStack> leaderboard = Commands.literal("leaderboard")
                    .requires(src -> Permissions.has(src, Permissions.LEADERBOARD))
                    .executes(ctx -> leaderboard(ctx.getSource(), Ranking.PLAYTIME));
            for (Ranking ranking : Ranking.available()) {
                leaderboard.then(Commands.literal(ranking.id).executes(ctx -> leaderboard(ctx.getSource(), ranking)));
            }
            dispatcher.register(leaderboard);
        }
        if (SoraConfig.TPS_COMMAND.get()) {
            dispatcher.register(Commands.literal("tps")
                    .requires(src -> Permissions.has(src, Permissions.TPS))
                    .executes(ctx -> tps(ctx.getSource())));
        }
        if (SoraConfig.MAP_COMMAND.get()) {
            dispatcher.register(Commands.literal("map")
                    .requires(src -> Permissions.has(src, Permissions.MAP))
                    .executes(ctx -> map(ctx.getSource())));
        }

        dispatcher.register(Commands.literal("sora")
                .requires(src -> Permissions.has(src, Permissions.ADMIN))
                .executes(ctx -> version(ctx.getSource()))
                .then(Commands.literal("reload").executes(ctx -> reload(ctx.getSource())))
                .then(Commands.literal("import").then(Commands.literal("bot")
                        .then(Commands.argument("folder", StringArgumentType.greedyString())
                                .executes(ctx -> importBot(ctx.getSource(), StringArgumentType.getString(ctx, "folder")))))));
    }

    static List<String> knownNames(CommandContext<CommandSourceStack> ctx) {
        return StatsData.get(ctx.getSource().getServer()).all().values().stream().map(PlayerStats::name).toList();
    }

    static Command<CommandSourceStack> done(Consumer<MinecraftServer> action) {
        return ctx -> {
            action.accept(ctx.getSource().getServer());
            Texts.reply(ctx.getSource(), "sora.admin.done");
            return 1;
        };
    }

    /**
     * The stats of the named player, or of the one running the command. Null, after telling
     * the source why, when there are none.
     */
    @Nullable
    static Map.Entry<UUID, PlayerStats> findStats(CommandSourceStack source, @Nullable String name, String consoleKey) {
        StatsData data = StatsData.get(source.getServer());
        Map.Entry<UUID, PlayerStats> entry;
        if (name == null) {
            ServerPlayer player = source.getPlayer();
            if (player == null) {
                Texts.fail(source, consoleKey);
                return null;
            }
            entry = data.get(player.getUUID()).map(s -> Map.entry(player.getUUID(), s)).orElse(null);
        } else {
            entry = data.findByName(name).orElse(null);
        }
        if (entry == null) {
            Texts.fail(source, "sora.stats.unknown", "player", name != null ? name : source.getTextName());
        }
        return entry;
    }

    private static int stats(CommandSourceStack source, @Nullable String name) {
        if (!StatsTracker.enabled()) {
            Texts.fail(source, "sora.stats.disabled");
            return 0;
        }
        Map.Entry<UUID, PlayerStats> entry = findStats(source, name, "sora.stats.console");
        if (entry == null) {
            return 0;
        }

        String lang = Texts.language(source);
        PlayerStats stats = entry.getValue();
        DateTimeFormatter dates = DateTimeFormatter.ofPattern(Lang.get(lang, "sora.date_format")).withZone(ZoneId.systemDefault());
        Texts.reply(source, "sora.stats",
                "player", stats.name(),
                "playtime", Texts.duration(lang, StatsTracker.playtime(entry.getKey(), stats)),
                "deaths", stats.deaths(),
                "advancements", stats.advancements(),
                "sessions", stats.sessions(),
                "first_seen", dates.format(Instant.ofEpochMilli(stats.firstSeen())));
        return 1;
    }

    private static int leaderboard(CommandSourceStack source, Ranking ranking) {
        if (!StatsTracker.enabled()) {
            Texts.fail(source, "sora.stats.disabled");
            return 0;
        }
        List<Ranking.Line> top = ranking.top(source.getServer(), SoraConfig.LEADERBOARD_SIZE.get());
        if (top.isEmpty()) {
            Texts.fail(source, "sora.leaderboard.empty");
            return 0;
        }

        String lang = Texts.language(source);
        Texts.reply(source, "sora.leaderboard.header",
                "count", top.size(),
                "criterion", Lang.get(lang, ranking.key()));
        for (int i = 0; i < top.size(); i++) {
            Ranking.Line line = top.get(i);
            Texts.reply(source, "sora.leaderboard.line",
                    "rank_color", Ranking.rankColor(i),
                    "rank", i + 1,
                    "player", line.name(),
                    "value", ranking.format(lang, line.value()));
        }
        return top.size();
    }

    private static int tps(CommandSourceStack source) {
        MinecraftServer server = source.getServer();
        Texts.reply(source, "sora.tps",
                "tps", TickMonitor.coloredTps(server),
                "mspt", TickMonitor.format(TickMonitor.mspt(server)));
        return 1;
    }

    private static int map(CommandSourceStack source) {
        String url = SoraConfig.MAP_URL.get().trim();
        if (url.isEmpty()) {
            Texts.fail(source, "sora.map.none");
            return 0;
        }
        Component link = Component.literal(Lang.get(Texts.language(source), "sora.map.open"))
                .withStyle(Style.EMPTY.withColor(ChatFormatting.GREEN).withUnderlined(true)
                        .withClickEvent(new ClickEvent(ClickEvent.Action.OPEN_URL, url))
                        .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.literal(url))));
        Texts.reply(source, "sora.map", "link", link);
        return 1;
    }

    private static int version(CommandSourceStack source) {
        String version = ModList.get().getModContainerById(Sora.MOD_ID)
                .map(c -> c.getModInfo().getVersion().toString())
                .orElse("?");
        Texts.reply(source, "sora.version", "version", version);
        return 1;
    }

    /** The folder is relative to the server's own folder, e.g. ../BotDiscord */
    private static int importBot(CommandSourceStack source, String folder) {
        BotImport.Result result;
        try {
            result = BotImport.run(source.getServer(), source.getServer().getServerDirectory().resolve(folder.trim()));
        } catch (NoSuchFileException e) {
            Texts.fail(source, "sora.import.not_found", "folder", e.getMessage());
            return 0;
        } catch (IOException e) {
            Texts.fail(source, "sora.import.failed", "error", e.getMessage());
            return 0;
        } catch (RuntimeException e) {
            // a file that is not what we expect, not a wrong path: worth the stack trace
            Sora.LOGGER.warn("Bot import failed", e);
            Texts.fail(source, "sora.import.failed", "error", e.getMessage());
            return 0;
        }
        Texts.reply(source, "sora.import.done", "players", result.players(), "places", result.places());
        if (!result.unknownPlayers().isEmpty()) {
            Texts.reply(source, "sora.import.unknown", "players", String.join(", ", result.unknownPlayers()));
        }
        Titles.refreshAll(source.getServer());
        return result.players() + result.places();
    }

    private static int reload(CommandSourceStack source) {
        Lang.load();
        Sora.reloadSettings();
        Titles.refreshAll(source.getServer());
        MapMarkers.placesChanged(source.getServer());
        Texts.reply(source, "sora.reloaded");
        return 1;
    }
}
