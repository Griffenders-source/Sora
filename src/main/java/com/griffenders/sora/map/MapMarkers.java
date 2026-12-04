package com.griffenders.sora.map;

import com.griffenders.sora.Sora;
import com.griffenders.sora.config.SoraConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

/**
 * Markers on the web map. Only BlueMap for now; its classes are only touched in
 * BlueMapMarkers, when the mod is there.
 */
@EventBusSubscriber(modid = Sora.MOD_ID)
public final class MapMarkers {
    private static final boolean BLUEMAP = ModList.get().isLoaded("bluemap");

    private MapMarkers() {
    }

    public static boolean available() {
        return BLUEMAP;
    }

    @SubscribeEvent
    static void onServerStarted(ServerStartedEvent event) {
        if (BLUEMAP) {
            BlueMapMarkers.start(event.getServer());
        }
    }

    public static void placesChanged(MinecraftServer server) {
        if (BLUEMAP) {
            BlueMapMarkers.updatePlaces(server);
        }
    }

    public static void eventStarted(MinecraftServer server, String label, BlockPos pos) {
        if (BLUEMAP && SoraConfig.MAP_EVENTS.get()) {
            BlueMapMarkers.showEvent(server, label, pos);
        }
    }

    public static void eventEnded(MinecraftServer server) {
        if (BLUEMAP) {
            BlueMapMarkers.showEvent(server, null, null);
        }
    }
}
