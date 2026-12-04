package com.griffenders.sora.text;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.griffenders.sora.Sora;
import com.griffenders.sora.config.SoraConfig;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentContents;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Server-side translations. Players don't have Sora's language files, so the server picks
 * the text itself. Files in config/sora/lang/ override or extend the bundled ones, and can
 * also hold vanilla or modded keys (advancement titles, entity names) used in Discord messages.
 */
public final class Lang {
    private static final String FALLBACK = "en_us";
    private static final List<String> BUNDLED = List.of("en_us", "fr_fr");
    private static final Pattern VANILLA_ARG = Pattern.compile("%(?:(\\d+)\\$)?([A-Za-z%])");

    private static volatile Map<String, Map<String, String>> tables = Map.of();

    private Lang() {
    }

    public static void load() {
        Map<String, Map<String, String>> loaded = new HashMap<>();
        for (String code : BUNDLED) {
            try (InputStream in = Lang.class.getResourceAsStream("/sora/lang/" + code + ".json")) {
                if (in != null) {
                    read(new InputStreamReader(in, StandardCharsets.UTF_8), loaded.computeIfAbsent(code, c -> new HashMap<>()));
                }
            } catch (IOException | RuntimeException e) {
                Sora.LOGGER.error("Could not read bundled language {}", code, e);
            }
        }

        Path dir = Sora.configDir().resolve("lang");
        try {
            Files.createDirectories(dir);
            try (Stream<Path> files = Files.list(dir)) {
                for (Path file : files.filter(f -> f.toString().endsWith(".json")).toList()) {
                    String name = file.getFileName().toString();
                    String code = name.substring(0, name.length() - 5).toLowerCase(Locale.ROOT);
                    try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                        read(reader, loaded.computeIfAbsent(code, c -> new HashMap<>()));
                    } catch (IOException | RuntimeException e) {
                        Sora.LOGGER.warn("Skipping {}: {}", file, e.getMessage());
                    }
                }
            }
        } catch (IOException e) {
            Sora.LOGGER.warn("Could not read {}", dir, e);
        }
        tables = loaded;
    }

    private static void read(Reader reader, Map<String, String> into) {
        JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
        for (Map.Entry<String, JsonElement> entry : json.entrySet()) {
            if (entry.getValue().isJsonPrimitive()) {
                into.put(entry.getKey(), entry.getValue().getAsString());
            }
        }
    }

    public static String server() {
        return SoraConfig.LANGUAGE.get();
    }

    public static String of(ServerPlayer player) {
        return SoraConfig.USE_CLIENT_LANGUAGE.get() ? player.getLanguage() : server();
    }

    public static String get(String lang, String key) {
        String value = lookup(lang, key);
        return value != null ? value : key;
    }

    @Nullable
    private static String lookup(String lang, String key) {
        String value = lookupLocalized(lang, key);
        if (value != null) {
            return value;
        }
        Map<String, String> fallback = tables.get(FALLBACK);
        return fallback != null ? fallback.get(key) : null;
    }

    @Nullable
    private static String lookupLocalized(String lang, String key) {
        Map<String, Map<String, String>> all = tables;
        String code = lang.toLowerCase(Locale.ROOT);

        Map<String, String> exact = all.get(code);
        if (exact != null && exact.containsKey(key)) {
            return exact.get(key);
        }
        // fr_ca, fr_be... use any other French we have before going to English
        int underscore = code.indexOf('_');
        if (underscore > 0) {
            String prefix = code.substring(0, underscore + 1);
            for (Map.Entry<String, Map<String, String>> table : all.entrySet()) {
                if (table.getKey().startsWith(prefix) && table.getValue().containsKey(key)) {
                    return table.getValue().get(key);
                }
            }
        }
        return null;
    }

    /** Default texts for the config files, in the two bundled languages. */
    public static Map<String, String> texts(String english, String french) {
        return new TreeMap<>(Map.of("en_us", english, "fr_fr", french));
    }

    /**
     * For texts written straight in a config file as {"en_us": "...", "fr_fr": "..."}: same
     * fallback order as the language files.
     */
    public static String pick(Map<String, String> texts, String lang, String otherwise) {
        if (texts == null || texts.isEmpty()) {
            return otherwise;
        }
        String code = lang.toLowerCase(Locale.ROOT);
        if (texts.containsKey(code)) {
            return texts.get(code);
        }
        int underscore = code.indexOf('_');
        String prefix = underscore > 0 ? code.substring(0, underscore + 1) : code;
        return texts.entrySet().stream()
                .filter(e -> e.getKey().startsWith(prefix))
                .map(Map.Entry::getValue)
                .findFirst()
                .orElse(texts.getOrDefault(FALLBACK, otherwise));
    }

    /**
     * Turns a component into plain text in the given language, using our tables for any
     * translation key they know (death messages, entity names...) and the server's own
     * English for the rest.
     */
    public static String render(Component component, String lang) {
        StringBuilder out = new StringBuilder(renderContents(component.getContents(), lang));
        for (Component sibling : component.getSiblings()) {
            out.append(render(sibling, lang));
        }
        return out.toString();
    }

    private static String renderContents(ComponentContents contents, String lang) {
        if (contents instanceof TranslatableContents translatable) {
            // no English fallback here: the server's own English is just as good for vanilla keys
            String pattern = lookupLocalized(lang, translatable.getKey());
            if (pattern != null) {
                Object[] args = translatable.getArgs();
                String[] rendered = new String[args.length];
                for (int i = 0; i < args.length; i++) {
                    rendered[i] = args[i] instanceof Component c ? render(c, lang) : String.valueOf(args[i]);
                }
                return formatVanilla(pattern, rendered);
            }
        }
        return MutableComponent.create(contents).getString();
    }

    private static String formatVanilla(String pattern, String[] args) {
        Matcher m = VANILLA_ARG.matcher(pattern);
        StringBuilder out = new StringBuilder();
        int next = 0;
        while (m.find()) {
            String replacement;
            if ("%".equals(m.group(2))) {
                replacement = "%";
            } else {
                int index = m.group(1) != null ? Integer.parseInt(m.group(1)) - 1 : next++;
                replacement = index >= 0 && index < args.length ? args[index] : "";
            }
            m.appendReplacement(out, Matcher.quoteReplacement(replacement));
        }
        m.appendTail(out);
        return out.toString();
    }
}
