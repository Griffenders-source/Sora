package com.griffenders.sora.util;

import com.google.gson.FieldNamingPolicy;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.griffenders.sora.Sora;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.function.Supplier;

/**
 * The detailed settings (events, loot, challenges) are lists and nested objects that TOML
 * handles badly, so they live in JSON files next to the .toml ones. A missing file is
 * written with the defaults, a broken one is left alone and the defaults are used. Options
 * added by a later version are written into existing files, so admins can see them.
 */
public final class JsonConfig {
    public static final Gson GSON = new GsonBuilder()
            .setPrettyPrinting()
            .disableHtmlEscaping()
            .setFieldNamingPolicy(FieldNamingPolicy.LOWER_CASE_WITH_UNDERSCORES)
            .create();

    private JsonConfig() {
    }

    public static <T> T load(String relativePath, Class<T> type, Supplier<T> defaults) {
        Path file = Sora.configDir().resolve(relativePath);
        if (Files.exists(file)) {
            try {
                JsonElement tree = JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8));
                T value = GSON.fromJson(tree, type);
                if (value != null) {
                    // the parsed value holds every option, the missing ones at their default
                    if (addMissing(tree, GSON.toJsonTree(value))) {
                        Sora.LOGGER.info("Added the new options to {}", file);
                        write(file, GSON.toJson(tree));
                    }
                    return value;
                }
            } catch (IOException | JsonParseException e) {
                Sora.LOGGER.error("{} could not be read, using the defaults until it is fixed: {}", file, e.getMessage());
                return defaults.get();
            }
        }
        T value = defaults.get();
        write(file, GSON.toJson(value));
        return value;
    }

    /** Copies into the file what it lacks, never changing a value already there. */
    private static boolean addMissing(JsonElement file, JsonElement complete) {
        boolean added = false;
        if (file instanceof JsonObject object && complete instanceof JsonObject all) {
            for (Map.Entry<String, JsonElement> entry : all.entrySet()) {
                JsonElement mine = object.get(entry.getKey());
                if (mine == null) {
                    object.add(entry.getKey(), entry.getValue());
                    added = true;
                } else {
                    added |= addMissing(mine, entry.getValue());
                }
            }
        } else if (file instanceof JsonArray array && complete instanceof JsonArray all && array.size() == all.size()) {
            for (int i = 0; i < array.size(); i++) {
                added |= addMissing(array.get(i), all.get(i));
            }
        }
        return added;
    }

    private static void write(Path file, String json) {
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, json, StandardCharsets.UTF_8);
        } catch (IOException e) {
            Sora.LOGGER.warn("Could not write {}", file, e);
        }
    }
}
