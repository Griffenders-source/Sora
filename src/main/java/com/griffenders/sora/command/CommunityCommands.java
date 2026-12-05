package com.griffenders.sora.command;

import com.griffenders.sora.Sora;
import com.griffenders.sora.board.Holograms;
import com.griffenders.sora.board.Leaderboards;
import com.griffenders.sora.bounty.Bounties;
import com.griffenders.sora.config.SoraConfig;
import com.griffenders.sora.goal.CommunityGoals;
import com.griffenders.sora.hunt.Hunt;
import com.griffenders.sora.menu.BountyMenu;
import com.griffenders.sora.menu.GoalMenu;
import com.griffenders.sora.stats.Ranking;
import com.griffenders.sora.text.Texts;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Display;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Optional;

@EventBusSubscriber(modid = Sora.MOD_ID)
public final class CommunityCommands {
    private static final double BOARD_REMOVE_RADIUS = 5;
    private static final double HOLOGRAM_RADIUS = 5;

    private CommunityCommands() {
    }

    @SubscribeEvent
    static void onRegisterCommands(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();

        dispatcher.register(Commands.literal("goal")
                .requires(src -> Permissions.has(src, Permissions.GOAL))
                .executes(ctx -> goal(ctx.getSource()))
                .then(Commands.literal("deposit").executes(ctx -> deposit(ctx.getSource().getPlayerOrException()))));

        dispatcher.register(Commands.literal("bounty")
                .requires(src -> Permissions.has(src, Permissions.BOUNTY))
                .executes(ctx -> bounty(ctx.getSource().getPlayerOrException())));

        dispatcher.register(Commands.literal("hunt")
                .requires(src -> Permissions.has(src, Permissions.HUNT))
                .executes(ctx -> hunt(ctx.getSource())));

        dispatcher.register(Commands.literal("sora")
                .requires(src -> Permissions.has(src, Permissions.ADMIN))
                .then(Commands.literal("goal")
                        .then(Commands.literal("next").executes(SoraCommands.done(CommunityGoals::next)))
                        .then(Commands.literal("stop").executes(SoraCommands.done(CommunityGoals::stop))))
                .then(Commands.literal("bounty")
                        .then(Commands.literal("reroll").executes(SoraCommands.done(Bounties::draw))))
                .then(Commands.literal("hunt")
                        .then(Commands.literal("start").executes(ctx -> {
                            boolean started = Hunt.start(ctx.getSource().getServer());
                            Texts.reply(ctx.getSource(), started ? "sora.admin.done" : "sora.hunt.no_route");
                            return started ? 1 : 0;
                        }))
                        .then(Commands.literal("stop").executes(ctx -> {
                            boolean stopped = Hunt.stop(ctx.getSource().getServer());
                            Texts.reply(ctx.getSource(), stopped ? "sora.admin.done" : "sora.hunt.none");
                            return stopped ? 1 : 0;
                        })))
                .then(Commands.literal("board")
                        .then(Commands.literal("create")
                                .then(Commands.argument("ranking", StringArgumentType.word())
                                        .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(
                                                Ranking.available().stream().map(r -> r.id), builder))
                                        .executes(ctx -> createBoard(ctx.getSource(), StringArgumentType.getString(ctx, "ranking")))))
                        .then(Commands.literal("remove").executes(ctx -> removeBoard(ctx.getSource())))
                        .then(Commands.literal("list").executes(ctx -> listBoards(ctx.getSource()))))
                .then(Commands.literal("hologram")
                        .then(Commands.literal("add").then(Commands.argument("text", StringArgumentType.greedyString())
                                .executes(ctx -> {
                                    Holograms.create(ctx.getSource().getPlayerOrException(), StringArgumentType.getString(ctx, "text"));
                                    Texts.reply(ctx.getSource(), "sora.admin.done");
                                    return 1;
                                })))
                        .then(Commands.literal("edit").then(Commands.argument("text", StringArgumentType.greedyString())
                                .executes(ctx -> editHologram(ctx.getSource(), StringArgumentType.getString(ctx, "text")))))
                        .then(Commands.literal("remove").executes(ctx -> editHologram(ctx.getSource(), null)))));
    }

    private static int editHologram(CommandSourceStack source, @Nullable String text) throws CommandSyntaxException {
        Optional<Display.TextDisplay> hologram = Holograms.closest(source.getPlayerOrException(), HOLOGRAM_RADIUS);
        if (hologram.isEmpty()) {
            Texts.fail(source, "sora.hologram.none_near", "radius", (int) HOLOGRAM_RADIUS);
            return 0;
        }
        if (text == null) {
            hologram.get().discard();
        } else {
            hologram.get().setText(Holograms.text(text));
        }
        Texts.reply(source, "sora.admin.done");
        return 1;
    }

    private static int goal(CommandSourceStack source) {
        if (!CommunityGoals.enabled()) {
            Texts.fail(source, "sora.goal.disabled");
            return 0;
        }
        if (source.getPlayer() != null && SoraConfig.CHEST_MENUS.get()) {
            GoalMenu.open(source.getPlayer());
            return 1;
        }
        List<Component> lines = CommunityGoals.status(source.getServer(), Texts.language(source), source.getPlayer());
        lines.forEach(line -> source.sendSuccess(() -> line, false));
        return 1;
    }

    private static int deposit(ServerPlayer player) {
        if (!CommunityGoals.enabled()) {
            Texts.send(player, "sora.goal.disabled");
            return 0;
        }
        int taken = CommunityGoals.deposit(player);
        if (taken < 0) {
            Texts.send(player, "sora.goal.nothing_to_deliver");
        } else if (taken == 0) {
            Texts.send(player, "sora.goal.no_items");
        }
        return Math.max(taken, 0);
    }

    private static int bounty(ServerPlayer player) {
        if (!SoraConfig.BOUNTIES_ENABLED.get()) {
            Texts.send(player, "sora.bounty.disabled");
            return 0;
        }
        if (SoraConfig.CHEST_MENUS.get() && !Bounties.progress(player).isEmpty()) {
            BountyMenu.open(player);
            return 1;
        }
        List<Component> lines = Bounties.status(player);
        if (lines.isEmpty()) {
            Texts.send(player, "sora.bounty.none");
            return 0;
        }
        lines.forEach(player::sendSystemMessage);
        return 1;
    }

    private static int hunt(CommandSourceStack source) {
        if (!SoraConfig.HUNT_ENABLED.get()) {
            Texts.fail(source, "sora.hunt.disabled");
            return 0;
        }
        Component status = Hunt.status(source.getServer(), Texts.language(source));
        if (status == null) {
            Texts.reply(source, "sora.hunt.none");
            return 0;
        }
        source.sendSuccess(() -> status, false);
        return 1;
    }

    private static int createBoard(CommandSourceStack source, String id) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        Optional<Ranking> ranking = Ranking.byId(id).filter(Ranking.available()::contains);
        if (ranking.isEmpty()) {
            Texts.fail(source, "sora.leaderboard.unknown", "criterion", id);
            return 0;
        }
        Leaderboards.create(player, ranking.get());
        Texts.reply(source, "sora.board.created");
        return 1;
    }

    private static int removeBoard(CommandSourceStack source) throws CommandSyntaxException {
        if (!Leaderboards.removeNear(source.getPlayerOrException(), BOARD_REMOVE_RADIUS)) {
            Texts.fail(source, "sora.board.none_near", "radius", (int) BOARD_REMOVE_RADIUS);
            return 0;
        }
        Texts.reply(source, "sora.board.removed");
        return 1;
    }

    private static int listBoards(CommandSourceStack source) {
        List<String> boards = Leaderboards.describe(source.getServer());
        if (boards.isEmpty()) {
            Texts.reply(source, "sora.board.empty");
            return 0;
        }
        boards.forEach(b -> source.sendSuccess(() -> Component.literal(b), false));
        return boards.size();
    }
}
