package com.griffenders.sora.command;

import com.griffenders.sora.Sora;
import com.griffenders.sora.player.Names;
import com.griffenders.sora.player.Roles;
import com.griffenders.sora.text.Texts;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@EventBusSubscriber(modid = Sora.MOD_ID)
public final class NameCommands {
    private NameCommands() {
    }

    @SubscribeEvent
    static void onRegisterCommands(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();

        dispatcher.register(Commands.literal("nick")
                .requires(src -> Permissions.has(src, Permissions.NICK))
                .then(Commands.literal("off").executes(ctx -> {
                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                    Names.setNickname(player, null);
                    Texts.send(player, "sora.nick.removed");
                    return 1;
                }))
                .then(Commands.argument("name", StringArgumentType.greedyString()).executes(ctx -> {
                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                    return nick(ctx.getSource(), player, StringArgumentType.getString(ctx, "name"),
                            Permissions.has(player, Permissions.NICK_COLORS));
                })));

        dispatcher.register(Commands.literal("sora")
                .requires(src -> Permissions.has(src, Permissions.ADMIN))
                .then(Commands.literal("nick")
                        .then(Commands.argument("player", EntityArgument.player())
                                .then(Commands.literal("off").executes(ctx -> {
                                    Names.setNickname(EntityArgument.getPlayer(ctx, "player"), null);
                                    Texts.reply(ctx.getSource(), "sora.admin.done");
                                    return 1;
                                }))
                                .then(Commands.argument("name", StringArgumentType.greedyString()).executes(ctx ->
                                        nick(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"),
                                                StringArgumentType.getString(ctx, "name"), true)))))
                .then(Commands.literal("role")
                        .then(Commands.literal("list").executes(ctx -> listRoles(ctx.getSource())))
                        .then(Commands.literal("give").then(Commands.argument("player", EntityArgument.player())
                                .then(roleArgument().executes(ctx -> changeRole(ctx.getSource(),
                                        EntityArgument.getPlayer(ctx, "player"), StringArgumentType.getString(ctx, "role"), true)))))
                        .then(Commands.literal("take").then(Commands.argument("player", EntityArgument.player())
                                .then(roleArgument().executes(ctx -> changeRole(ctx.getSource(),
                                        EntityArgument.getPlayer(ctx, "player"), StringArgumentType.getString(ctx, "role"), false)))))
                        .then(Commands.literal("show").then(Commands.argument("player", EntityArgument.player())
                                .executes(ctx -> showRoles(ctx.getSource(), EntityArgument.getPlayer(ctx, "player")))))));
    }

    private static RequiredArgumentBuilder<CommandSourceStack, String> roleArgument() {
        return Commands.argument("role", StringArgumentType.word())
                .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(Roles.all().stream().map(r -> r.id), builder));
    }

    private static int nick(CommandSourceStack source, ServerPlayer player, String nick, boolean colors) {
        if (!Names.nicknamesEnabled()) {
            Texts.fail(source, "sora.nick.disabled");
            return 0;
        }
        String trimmed = nick.trim();
        Optional<String> problem = Names.problem(player, trimmed, colors);
        if (problem.isPresent()) {
            Texts.fail(source, problem.get(), "name", Names.strip(trimmed));
            return 0;
        }
        Names.setNickname(player, trimmed);
        Texts.reply(source, "sora.nick.set", "player", player.getGameProfile().getName(), "name", Texts.format(trimmed));
        return 1;
    }

    private static int listRoles(CommandSourceStack source) {
        String lang = Texts.language(source);
        List<Roles.Role> roles = Roles.all();
        if (roles.isEmpty()) {
            Texts.reply(source, "sora.role.none");
            return 0;
        }
        for (Roles.Role role : roles) {
            Texts.reply(source, "sora.role.line", "id", role.id, "name", Texts.format(role.name(lang)), "priority", role.priority);
        }
        return roles.size();
    }

    private static int changeRole(CommandSourceStack source, ServerPlayer player, String role, boolean give) {
        if (Roles.byId(role).isEmpty()) {
            Texts.fail(source, "sora.role.unknown", "role", role);
            return 0;
        }
        boolean changed = give ? Roles.give(player, role) : Roles.take(player, role);
        Names.refresh(player);
        // the commands a player can use depend on the roles
        player.server.getCommands().sendCommands(player);
        Texts.reply(source, changed ? "sora.admin.done" : "sora.role.unchanged");
        return changed ? 1 : 0;
    }

    private static int showRoles(CommandSourceStack source, ServerPlayer player) {
        String lang = Texts.language(source);
        String roles = Roles.of(player).stream().map(r -> Names.strip(r.name(lang))).collect(Collectors.joining(", "));
        Texts.reply(source, "sora.role.of", "player", player.getGameProfile().getName(),
                "roles", roles.isEmpty() ? Component.literal("-") : Component.literal(roles));
        return 1;
    }
}
