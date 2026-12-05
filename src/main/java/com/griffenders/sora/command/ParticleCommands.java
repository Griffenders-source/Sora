package com.griffenders.sora.command;

import com.griffenders.sora.Sora;
import com.griffenders.sora.config.SoraConfig;
import com.griffenders.sora.menu.ParticleMenu;
import com.griffenders.sora.particle.ParticleEffects;
import com.griffenders.sora.text.Lang;
import com.griffenders.sora.text.Texts;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.util.Map;

@EventBusSubscriber(modid = Sora.MOD_ID)
public final class ParticleCommands {
    private ParticleCommands() {
    }

    @SubscribeEvent
    static void onRegisterCommands(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();

        dispatcher.register(Commands.literal("particles")
                .requires(src -> Permissions.has(src, Permissions.PARTICLES))
                .executes(ctx -> {
                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                    if (ParticleEffects.enabled() && SoraConfig.CHEST_MENUS.get()) {
                        ParticleMenu.open(player);
                        return 1;
                    }
                    return list(player);
                })
                .then(Commands.literal("off").executes(ctx -> takeOff(ctx.getSource().getPlayerOrException())))
                .then(effectArgument().executes(ctx -> wear(ctx.getSource().getPlayerOrException(),
                        StringArgumentType.getString(ctx, "effect")))));

        dispatcher.register(Commands.literal("sora")
                .requires(src -> Permissions.has(src, Permissions.ADMIN))
                .then(Commands.literal("particles")
                        .then(Commands.argument("player", EntityArgument.player())
                                .then(Commands.literal("off").executes(ctx -> {
                                    ParticleEffects.wear(EntityArgument.getPlayer(ctx, "player"), null);
                                    Texts.reply(ctx.getSource(), "sora.admin.done");
                                    return 1;
                                }))
                                .then(effectArgument().executes(ctx -> dress(ctx.getSource(),
                                        EntityArgument.getPlayer(ctx, "player"), StringArgumentType.getString(ctx, "effect")))))));
    }

    private static RequiredArgumentBuilder<CommandSourceStack, String> effectArgument() {
        return Commands.argument("effect", StringArgumentType.word())
                .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(ParticleEffects.effects().keySet(), builder));
    }

    private static int list(ServerPlayer player) {
        if (!ParticleEffects.enabled()) {
            Texts.send(player, "sora.particles.disabled");
            return 0;
        }
        String lang = Lang.of(player);
        String worn = ParticleEffects.worn(player);
        Texts.send(player, "sora.particles.header");
        for (Map.Entry<String, ParticleEffects.Effect> entry : ParticleEffects.effects().entrySet()) {
            String id = entry.getKey();
            ParticleEffects.Effect effect = entry.getValue();
            Component name = Texts.format(effect.name(lang, id));
            if (id.equals(worn)) {
                Texts.send(player, "sora.particles.worn", "name", name);
            } else if (ParticleEffects.canWear(player, effect)) {
                Component hover = Texts.tr(lang, "sora.particles.click");
                player.sendSystemMessage(Texts.tr(lang, "sora.particles.available", "name", name).copy()
                        .withStyle(style -> style
                                .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/particles " + id))
                                .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, hover))));
            } else {
                String colorless = effect.name(lang, id).replaceAll("&[0-9a-fk-or]", "");
                Texts.send(player, "sora.particles.locked", "name", colorless, "condition", ParticleEffects.condition(effect, lang));
            }
        }
        if (worn != null) {
            Texts.send(player, "sora.particles.how_off");
        }
        return 1;
    }

    private static int wear(ServerPlayer player, String id) {
        if (!ParticleEffects.enabled()) {
            Texts.send(player, "sora.particles.disabled");
            return 0;
        }
        ParticleEffects.Effect effect = ParticleEffects.effects().get(id);
        String lang = Lang.of(player);
        if (effect == null) {
            Texts.send(player, "sora.particles.unknown", "effect", id);
            return 0;
        }
        if (!ParticleEffects.canWear(player, effect)) {
            Texts.send(player, "sora.particles.not_unlocked", "name", Texts.format(effect.name(lang, id)),
                    "condition", ParticleEffects.condition(effect, lang));
            return 0;
        }
        ParticleEffects.wear(player, id);
        Texts.send(player, "sora.particles.wearing", "name", Texts.format(effect.name(lang, id)));
        return 1;
    }

    private static int takeOff(ServerPlayer player) {
        ParticleEffects.wear(player, null);
        Texts.send(player, "sora.particles.off");
        return 1;
    }

    private static int dress(CommandSourceStack source, ServerPlayer player, String id) {
        ParticleEffects.Effect effect = ParticleEffects.effects().get(id);
        if (effect == null) {
            Texts.fail(source, "sora.particles.unknown", "effect", id);
            return 0;
        }
        ParticleEffects.wear(player, id);
        Texts.reply(source, "sora.admin.done");
        return 1;
    }
}
