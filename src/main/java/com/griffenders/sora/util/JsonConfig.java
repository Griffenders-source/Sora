package com.griffenders.sora.util;

import com.google.gson.FieldNamingPolicy;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import com.griffenders.sora.Sora;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.Supplier;

/**
 * The detailed settings (events, loot, challenges) are lists and nested objects that TOML
 * handles badly, so they live in JSON files next to the .toml ones. A missing file is
 * written with the defaults, a broken one is left alone and the defaults are used.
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
            try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                T value = GSON.fromJson(reader, type);
                if (value != null) {
                    return value;
                }
            } catch (IOException | JsonParseException e) {
                Sora.LOGGER.error("{} could not be read, using the defaults until it is fixed: {}", file, e.getMessage());
                return defaults.get();
            }
        }
        T value = defaults.get();
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, GSON.toJson(value), StandardCharsets.UTF_8);
        } catch (IOException e) {
            Sora.LOGGER.warn("Could not write {}", file, e);
        }
        return value;
    }
}
