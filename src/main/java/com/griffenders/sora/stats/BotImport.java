package com.griffenders.sora.stats;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.griffenders.sora.map.MapMarkers;
import com.griffenders.sora.map.PlacesData;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.players.GameProfileCache;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Reads what the old Terranautics Discord bot kept in its folder: stats.json (by player name)
 * and marqueurs.json (map places). Meant to be run once when switching from the bot to Sora.
 */
public final class BotImport {
    private static final Map<String, String> BOT_DIMENSIONS = Map.of(
            "overworld", "minecraft:overworld",
            "nether", "minecraft:the_nether",
            "end", "minecraft:the_end",
            "aether", "aether:the_aether",
            "mining", "allthemodium:mining",
            "the_other", "allthemodium:the_other");

    public record Result(int players, List<String> unknownPlayers, int places) {
    }

    private BotImport() {
    }

    public static Result run(MinecraftServer server, Path folder) throws IOException {
        Path statsFile = folder.resolve("stats.json");
        Path placesFile = folder.resolve("marqueurs.json");
        if (!Files.isRegularFile(statsFile) && !Files.isRegularFile(placesFile)) {
            throw new NoSuchFileException(folder.toAbsolutePath().toString());
        }
        int players = 0;
        List<String> unknown = new ArrayList<>();
        JsonObject all = Files.isRegularFile(statsFile) ? read(statsFile).getAsJsonObject("players") : null;
        if (all != null) {
            StatsData data = StatsData.get(server);
            for (Map.Entry<String, JsonElement> entry : all.entrySet()) {
                String name = entry.getKey();
                Optional<UUID> uuid = uuidOf(server, name);
                if (uuid.isEmpty()) {
                    unknown.add(name);
                    continue;
                }
                JsonObject p = entry.getValue().getAsJsonObject();
                data.getOrCreate(uuid.get(), name).merge(
                        number(p, "playtimeMs"), (int) number(p, "deaths"), (int) number(p, "advancements"),
                        (int) number(p, "sessions"), number(p, "firstSeen"), number(p, "lastSeen"));
                players++;
            }
            data.setDirty();
        }
        int places = Files.isRegularFile(placesFile) ? importPlaces(server, read(placesFile)) : 0;
        return new Result(players, unknown, places);
    }

    private static int importPlaces(MinecraftServer server, JsonObject markers) {
        PlacesData places = PlacesData.get(server);
        int added = 0;
        for (JsonElement element : markers.asMap().values()) {
            JsonObject m = element.getAsJsonObject();
            String label = m.has("label") ? m.get("label").getAsString() : "";
            if (label.isBlank() || places.find(label).isPresent()) {
                continue;
            }
            String dim = m.has("dim") ? m.get("dim").getAsString() : "overworld";
            String author = m.has("by") ? m.get("by").getAsString() : "";
            BlockPos pos = new BlockPos((int) number(m, "x"), (int) number(m, "y"), (int) number(m, "z"));
            places.add(new PlacesData.Place(label, BOT_DIMENSIONS.getOrDefault(dim, dim), pos,
                    uuidOf(server, author).orElse(new UUID(0, 0)), author));
            added++;
        }
        if (added > 0) {
            MapMarkers.placesChanged(server);
        }
        return added;
    }

    private static JsonObject read(Path file) throws IOException {
        return JsonParser.parseString(Files.readString(file)).getAsJsonObject();
    }

    private static long number(JsonObject o, String key) {
        JsonElement e = o.get(key);
        return e == null || e.isJsonNull() ? 0 : e.getAsLong();
    }

    /** The bot only knew names: the server's user cache knows everyone who ever joined. */
    private static Optional<UUID> uuidOf(MinecraftServer server, String name) {
        if (name.isBlank()) {
            return Optional.empty();
        }
        if (!server.usesAuthentication()) {
            return Optional.of(UUIDUtil.createOfflinePlayerUUID(name));
        }
        GameProfileCache cache = server.getProfileCache();
        return cache == null ? Optional.empty() : cache.get(name).map(GameProfile::getId);
    }
}
