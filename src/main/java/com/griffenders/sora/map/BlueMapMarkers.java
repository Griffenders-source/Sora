package com.griffenders.sora.map;

import com.griffenders.sora.config.SoraConfig;
import com.griffenders.sora.text.Lang;
import de.bluecolored.bluemap.api.BlueMapAPI;
import de.bluecolored.bluemap.api.BlueMapMap;
import de.bluecolored.bluemap.api.markers.MarkerSet;
import de.bluecolored.bluemap.api.markers.POIMarker;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import org.jetbrains.annotations.Nullable;

final class BlueMapMarkers {
    private static final String PLACES = "sora_places";
    private static final String EVENT = "sora_event";

    private static MinecraftServer running;
    private static boolean listening;
    @Nullable
    private static String eventLabel;
    @Nullable
    private static BlockPos eventPos;

    private BlueMapMarkers() {
    }

    static void start(MinecraftServer server) {
        running = server;
        if (!listening) {
            listening = true;
            // runs again after every BlueMap reload, which drops the markers added through the API
            BlueMapAPI.onEnable(api -> running.execute(() -> {
                updatePlaces(running);
                updateEvent(running);
            }));
        }
    }

    static void updatePlaces(MinecraftServer server) {
        BlueMapAPI api = BlueMapAPI.getInstance().orElse(null);
        if (api == null) {
            return;
        }
        boolean shown = SoraConfig.MAP_PLACES.get();
        PlacesData places = PlacesData.get(server);
        String label = Lang.get(Lang.server(), "sora.place.map_label");
        for (ServerLevel level : server.getAllLevels()) {
            String dimension = level.dimension().location().toString();
            MarkerSet set = MarkerSet.builder().label(label).toggleable(true).build();
            for (PlacesData.Place place : places.all()) {
                if (place.dimension().equals(dimension)) {
                    BlockPos pos = place.pos();
                    set.getMarkers().put(place.key(), POIMarker.builder()
                            .label(place.name())
                            .position(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5)
                            .build());
                }
            }
            api.getWorld(level).ifPresent(world -> {
                for (BlueMapMap map : world.getMaps()) {
                    if (shown) {
                        map.getMarkerSets().put(PLACES, set);
                    } else {
                        map.getMarkerSets().remove(PLACES);
                    }
                }
            });
        }
    }

    static void showEvent(MinecraftServer server, @Nullable String label, @Nullable BlockPos pos) {
        eventLabel = label;
        eventPos = pos;
        updateEvent(server);
    }

    private static void updateEvent(MinecraftServer server) {
        BlueMapAPI api = BlueMapAPI.getInstance().orElse(null);
        if (api == null) {
            return;
        }
        // events always happen in the overworld
        api.getWorld(server.overworld()).ifPresent(world -> {
            for (BlueMapMap map : world.getMaps()) {
                if (eventLabel == null || eventPos == null) {
                    map.getMarkerSets().remove(EVENT);
                    continue;
                }
                MarkerSet set = MarkerSet.builder().label(Lang.get(Lang.server(), "sora.event.map_label")).build();
                set.getMarkers().put("current", POIMarker.builder()
                        .label(eventLabel)
                        .position(eventPos.getX() + 0.5, eventPos.getY() + 0.5, eventPos.getZ() + 0.5)
                        .build());
                map.getMarkerSets().put(EVENT, set);
            }
        });
    }
}
