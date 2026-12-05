package com.griffenders.sora.command;

import com.griffenders.sora.Sora;
import com.griffenders.sora.arena.Arena;
import com.griffenders.sora.menu.MainMenu;
import com.griffenders.sora.progress.ServerProgress;
import com.griffenders.sora.text.Msg;
import com.griffenders.sora.text.Texts;
import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

@EventBusSubscriber(modid = Sora.MOD_ID)
public final class ArenaCommands {
    private ArenaCommands() {
    }

    @SubscribeEvent
    static void onRegisterCommands(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();

        dispatcher.register(Commands.literal("arena")
                .requires(src -> Permissions.has(src, Permissions.ARENA))
                .executes(ctx -> {
                    if (!ready(ctx.getSource())) {
                        return 0;
                    }
                    Arena.status(ctx.getSource());
                    return 1;
                })
                .then(Commands.literal("join").executes(ctx -> {
                    if (!ready(ctx.getSource())) {
                        return 0;
                    }
                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                    String answer = Arena.join(player);
                    Texts.send(player, answer);
                    return answer.equals("sora.arena.joined") ? 1 : 0;
                }))
                .then(Commands.literal("leave").executes(ctx -> {
                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                    if (!Arena.leave(player)) {
                        Texts.send(player, "sora.arena.not_in");
                        return 0;
                    }
                    return 1;
                })));

        dispatcher.register(Commands.literal("progress")
                .requires(src -> Permissions.has(src, Permissions.PROGRESS))
                .executes(ctx -> {
                    Msg status = ServerProgress.status(ctx.getSource().getServer());
                    String lang = Texts.language(ctx.getSource());
                    ctx.getSource().sendSuccess(() -> status.in(lang), false);
                    return 1;
                }));

        dispatcher.register(Commands.literal("menu")
                .requires(src -> Permissions.has(src, Permissions.MENU) && MainMenu.enabled())
                .executes(ctx -> {
                    MainMenu.open(ctx.getSource().getPlayerOrException());
                    return 1;
                }));

        dispatcher.register(Commands.literal("sora")
                .requires(src -> Permissions.has(src, Permissions.ADMIN))
                .then(Commands.literal("arena")
                        .then(Commands.literal("set").executes(ctx -> {
                            Arena.place(ctx.getSource().getPlayerOrException());
                            Texts.reply(ctx.getSource(), "sora.arena.placed", "radius", Arena.radius());
                            return 1;
                        }))
                        .then(Commands.literal("remove").executes(ctx -> {
                            Arena.remove(ctx.getSource().getServer());
                            Texts.reply(ctx.getSource(), "sora.admin.done");
                            return 1;
                        }))
                        .then(Commands.literal("stop").executes(ctx -> {
                            Arena.stop(ctx.getSource().getServer());
                            Texts.reply(ctx.getSource(), "sora.admin.done");
                            return 1;
                        }))));
    }

    private static boolean ready(CommandSourceStack source) {
        if (!Arena.enabled()) {
            Texts.fail(source, "sora.arena.disabled");
            return false;
        }
        if (!Arena.isSet(source.getServer())) {
            Texts.fail(source, "sora.arena.not_set");
            return false;
        }
        return true;
    }
}
