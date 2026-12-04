package com.griffenders.sora.command;

import com.griffenders.sora.Sora;
import com.griffenders.sora.compat.FtbQuests;
import com.griffenders.sora.config.SoraConfig;
import com.griffenders.sora.stats.PlayerStats;
import com.griffenders.sora.stats.StatsTracker;
import com.griffenders.sora.summary.WeeklySummary;
import com.griffenders.sora.text.Texts;
import com.griffenders.sora.title.Titles;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

@EventBusSubscriber(modid = Sora.MOD_ID)
public final class PlayerCommands {
    private PlayerCommands() {
    }

    @SubscribeEvent
    static void onRegisterCommands(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();

        // not /title: vanilla already has it, for operators
        dispatcher.register(Commands.literal("rank")
                .requires(src -> Permissions.has(src, Permissions.RANK))
                .executes(ctx -> rank(ctx.getSource(), null))
                .then(Commands.argument("player", StringArgumentType.word())
                        .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(SoraCommands.knownNames(ctx), builder))
                        .executes(ctx -> rank(ctx.getSource(), StringArgumentType.getString(ctx, "player")))));

        dispatcher.register(Commands.literal("summary")
                .requires(src -> Permissions.has(src, Permissions.SUMMARY))
                .executes(ctx -> summary(ctx.getSource())));

        dispatcher.register(Commands.literal("sora")
                .requires(src -> Permissions.has(src, Permissions.ADMIN))
                .then(Commands.literal("summary")
                        .then(Commands.literal("post").executes(ctx -> {
                            boolean posted = WeeklySummary.publish(ctx.getSource().getServer());
                            Texts.reply(ctx.getSource(), posted ? "sora.admin.done" : "sora.summary.quiet_week");
                            return posted ? 1 : 0;
                        }))));
    }

    private static int rank(CommandSourceStack source, @Nullable String name) {
        if (!Titles.enabled()) {
            Texts.fail(source, "sora.rank.disabled");
            return 0;
        }
        Map.Entry<UUID, PlayerStats> entry = SoraCommands.findStats(source, name, "sora.rank.console");
        if (entry == null) {
            return 0;
        }

        String lang = Texts.language(source);
        PlayerStats stats = entry.getValue();
        Titles.Tier held = Titles.held(stats);
        Texts.reply(source, "sora.rank.current",
                "player", stats.name(),
                "title", held != null ? Texts.format(held.name(lang)) : Texts.tr(lang, "sora.rank.none"));

        List<Titles.Tier> tiers = Titles.tiers();
        int next = Titles.indexOf(stats.title()) + 1;
        if (next < tiers.size()) {
            Titles.Tier tier = tiers.get(next);
            String how = Titles.describe(tier, lang);
            if (how.isEmpty()) {
                Texts.reply(source, "sora.rank.next_free", "title", Texts.format(tier.name(lang)));
            } else {
                Texts.reply(source, "sora.rank.next", "title", Texts.format(tier.name(lang)), "how", how);
            }
        } else {
            Texts.reply(source, "sora.rank.top");
        }

        long hours = TimeUnit.MILLISECONDS.toHours(StatsTracker.playtime(entry.getKey(), stats));
        if (FtbQuests.loaded()) {
            Texts.reply(source, "sora.rank.progress_quests",
                    "hours", hours, "advancements", stats.advancements(), "quests", stats.quests());
        } else {
            Texts.reply(source, "sora.rank.progress", "hours", hours, "advancements", stats.advancements());
        }
        return 1;
    }

    private static int summary(CommandSourceStack source) {
        if (!SoraConfig.SUMMARY_ENABLED.get()) {
            Texts.fail(source, "sora.summary.disabled");
            return 0;
        }
        ServerPlayer player = source.getPlayer();
        if (player == null || !WeeklySummary.showLast(player)) {
            Texts.reply(source, "sora.summary.none");
            return 0;
        }
        return 1;
    }
}
