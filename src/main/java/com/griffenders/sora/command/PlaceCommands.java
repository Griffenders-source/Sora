package com.griffenders.sora.command;

import com.griffenders.sora.Sora;
import com.griffenders.sora.config.SoraConfig;
import com.griffenders.sora.map.MapMarkers;
import com.griffenders.sora.map.PlacesData;
import com.griffenders.sora.text.Texts;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * /places add|remove|list: places shown on the web map. Only there when BlueMap is installed.
 * Not /place, which vanilla already uses for structures.
 */
@EventBusSubscriber(modid = Sora.MOD_ID)
public final class PlaceCommands {
    private static final int MAX_NAME_LENGTH = 40;

    private PlaceCommands() {
    }

    @SubscribeEvent
    static void onRegisterCommands(RegisterCommandsEvent event) {
        if (!MapMarkers.available()) {
            return;
        }
        event.getDispatcher().register(Commands.literal("places")
                .requires(src -> Permissions.has(src, Permissions.PLACE))
                .then(Commands.literal("add")
                        .then(Commands.argument("name", StringArgumentType.greedyString())
                                .executes(ctx -> add(ctx.getSource(), StringArgumentType.getString(ctx, "name")))))
                .then(Commands.literal("remove")
                        .then(Commands.argument("name", StringArgumentType.greedyString())
                                .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(
                                        PlacesData.get(ctx.getSource().getServer()).all().stream().map(PlacesData.Place::name), builder))
                                .executes(ctx -> remove(ctx.getSource(), StringArgumentType.getString(ctx, "name")))))
                .then(Commands.literal("list").executes(ctx -> list(ctx.getSource()))));
    }

    private static boolean enabled(CommandSourceStack source) {
        if (!SoraConfig.MAP_PLACES.get()) {
            Texts.fail(source, "sora.place.disabled");
            return false;
        }
        return true;
    }

    private static int add(CommandSourceStack source, String name) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        if (!enabled(source)) {
            return 0;
        }
        name = name.trim();
        if (name.length() > MAX_NAME_LENGTH) {
            Texts.fail(source, "sora.place.too_long", "max", MAX_NAME_LENGTH);
            return 0;
        }
        PlacesData places = PlacesData.get(source.getServer());
        if (places.find(name).isPresent()) {
            Texts.fail(source, "sora.place.exists", "name", name);
            return 0;
        }
        BlockPos pos = player.blockPosition();
        places.add(new PlacesData.Place(name, player.level().dimension().location().toString(), pos,
                player.getUUID(), player.getGameProfile().getName()));
        MapMarkers.placesChanged(source.getServer());
        Texts.reply(source, "sora.place.added", "name", name, "x", pos.getX(), "y", pos.getY(), "z", pos.getZ());
        return 1;
    }

    private static int remove(CommandSourceStack source, String name) {
        if (!enabled(source)) {
            return 0;
        }
        PlacesData places = PlacesData.get(source.getServer());
        PlacesData.Place place = places.find(name).orElse(null);
        if (place == null) {
            Texts.fail(source, "sora.place.unknown", "name", name.trim());
            return 0;
        }
        ServerPlayer player = source.getPlayer();
        boolean own = player != null && player.getUUID().equals(place.author());
        if (!own && !Permissions.has(source, Permissions.ADMIN)) {
            Texts.fail(source, "sora.place.not_yours", "player", place.authorName());
            return 0;
        }
        places.remove(place);
        MapMarkers.placesChanged(source.getServer());
        Texts.reply(source, "sora.place.removed", "name", place.name());
        return 1;
    }

    private static int list(CommandSourceStack source) {
        if (!enabled(source)) {
            return 0;
        }
        PlacesData places = PlacesData.get(source.getServer());
        if (places.all().isEmpty()) {
            Texts.reply(source, "sora.place.empty");
            return 0;
        }
        Texts.reply(source, "sora.place.header", "count", places.all().size());
        for (PlacesData.Place place : places.all()) {
            BlockPos pos = place.pos();
            ResourceLocation dimension = ResourceLocation.tryParse(place.dimension());
            Texts.reply(source, "sora.place.line",
                    "name", place.name(),
                    "x", pos.getX(), "y", pos.getY(), "z", pos.getZ(),
                    "dimension", dimension != null ? dimension.getPath() : place.dimension(),
                    "player", place.authorName());
        }
        return 1;
    }
}
