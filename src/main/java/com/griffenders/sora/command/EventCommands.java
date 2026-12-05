package com.griffenders.sora.command;

import com.griffenders.sora.Sora;
import com.griffenders.sora.challenge.DailyChallenge;
import com.griffenders.sora.config.SoraConfig;
import com.griffenders.sora.event.EventVote;
import com.griffenders.sora.event.Events;
import com.griffenders.sora.event.EventsData;
import com.griffenders.sora.event.SoraEvent;
import com.griffenders.sora.text.Lang;
import com.griffenders.sora.text.Texts;
import com.griffenders.sora.treasure.TreasureHunt;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.util.concurrent.TimeUnit;

@EventBusSubscriber(modid = Sora.MOD_ID)
public final class EventCommands {
    private EventCommands() {
    }

    @SubscribeEvent
    static void onRegisterCommands(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();

        dispatcher.register(Commands.literal("event")
                .requires(src -> Permissions.has(src, Permissions.EVENT))
                .executes(ctx -> status(ctx.getSource()))
                .then(Commands.literal("vote").executes(ctx -> {
                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                    String answer = EventVote.vote(player);
                    if (!answer.equals("sora.vote.counted")) {
                        Texts.send(player, answer);
                    }
                    return 1;
                })));
        dispatcher.register(Commands.literal("challenge")
                .requires(src -> Permissions.has(src, Permissions.CHALLENGE))
                .executes(ctx -> challenge(ctx.getSource())));
        dispatcher.register(Commands.literal("treasure")
                .requires(src -> Permissions.has(src, Permissions.TREASURE))
                .executes(ctx -> treasure(ctx.getSource())));

        dispatcher.register(Commands.literal("sora")
                .requires(src -> Permissions.has(src, Permissions.ADMIN))
                .then(Commands.literal("event")
                        .then(Commands.literal("list").executes(ctx -> list(ctx.getSource())))
                        .then(Commands.literal("stop").executes(ctx -> stop(ctx.getSource())))
                        .then(Commands.literal("start")
                                .then(Commands.argument("event", StringArgumentType.word())
                                        .suggests((ctx, b) -> SharedSuggestionProvider.suggest(Events.all().stream().map(SoraEvent::id), b))
                                        .executes(ctx -> start(ctx.getSource(), StringArgumentType.getString(ctx, "event"), false))
                                        .then(Commands.literal("force")
                                                .executes(ctx -> start(ctx.getSource(), StringArgumentType.getString(ctx, "event"), true))))))
                .then(Commands.literal("challenge")
                        .then(Commands.literal("reroll").executes(SoraCommands.done(DailyChallenge::reroll))))
                .then(Commands.literal("treasure")
                        .then(Commands.literal("reroll").executes(SoraCommands.done(TreasureHunt::reroll)))));
    }

    private static int status(CommandSourceStack source) {
        SoraEvent<?> current = Events.current();
        String lang = Texts.language(source);
        if (current == null || current.silent()) {
            Texts.reply(source, "sora.event.none");
            return 0;
        }
        BlockPos pos = current.location();
        Texts.reply(source, "sora.event.status",
                "name", current.name().in(lang),
                "minutes", Math.max(1, TimeUnit.MILLISECONDS.toMinutes(Events.millisLeft())),
                "intro", current.intro().in(lang));
        if (pos != null) {
            Texts.reply(source, "sora.event.status_location", "x", pos.getX(), "y", pos.getY(), "z", pos.getZ());
        }
        return 1;
    }

    private static int challenge(CommandSourceStack source) {
        if (!SoraConfig.CHALLENGE_ENABLED.get()) {
            Texts.fail(source, "sora.challenge.disabled");
            return 0;
        }
        DailyChallenge.Challenge today = DailyChallenge.today(source.getServer());
        ServerPlayer player = source.getPlayer();
        if (today == null) {
            Texts.reply(source, "sora.challenge.none");
            return 0;
        }
        String lang = Texts.language(source);
        if (player == null) {
            Texts.reply(source, "sora.challenge.today", "challenge", today.name(lang));
            return 1;
        }
        boolean done = EventsData.get(source.getServer()).challengeDone.contains(player.getUUID());
        Texts.reply(source, done ? "sora.challenge.today_done" : "sora.challenge.progress",
                "challenge", today.name(lang),
                "progress", Math.min(DailyChallenge.progress(player, today), today.goal),
                "goal", today.goal);
        return 1;
    }

    private static int treasure(CommandSourceStack source) {
        if (!SoraConfig.TREASURE_ENABLED.get()) {
            Texts.fail(source, "sora.treasure.disabled");
            return 0;
        }
        Component status = TreasureHunt.status(source.getServer(), Texts.language(source));
        if (status == null) {
            Texts.reply(source, "sora.treasure.none");
            return 0;
        }
        source.sendSuccess(() -> status, false);
        return 1;
    }

    private static int list(CommandSourceStack source) {
        String lang = Texts.language(source);
        for (SoraEvent<?> event : Events.all()) {
            Texts.reply(source, "sora.event.list_line",
                    "id", event.id(),
                    "name", event.name().in(lang),
                    "state", Lang.get(lang, event.settings().enabled ? "sora.event.enabled" : "sora.event.disabled"));
        }
        return 1;
    }

    private static int start(CommandSourceStack source, String id, boolean force) {
        SoraEvent<?> event = Events.byId(id).orElse(null);
        if (event == null) {
            Texts.fail(source, "sora.event.unknown", "id", id);
            return 0;
        }
        try {
            Events.launch(source.getServer(), event, force);
            Texts.reply(source, "sora.event.launched", "name", event.name().in(Texts.language(source)));
            return 1;
        } catch (SoraEvent.CannotStart e) {
            Texts.fail(source, "sora.event.cannot_start", "reason", e.reason().in(Texts.language(source)));
            return 0;
        }
    }

    private static int stop(CommandSourceStack source) {
        if (Events.current() == null) {
            Texts.fail(source, "sora.event.none_running");
            return 0;
        }
        Events.finish(source.getServer(), false);
        Texts.reply(source, "sora.admin.done");
        return 1;
    }
}
