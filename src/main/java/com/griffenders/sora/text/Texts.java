package com.griffenders.sora.text;

import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;

/**
 * Builds chat components from language templates. Templates use {name} placeholders and
 * the classic &amp; colour codes (&amp;6 gold, &amp;l bold, &amp;r reset...), which server owners
 * already know from other plugins and mods.
 */
public final class Texts {
    private Texts() {
    }

    public static Component format(String template, Object... args) {
        Map<String, Object> values = toMap(args);
        MutableComponent root = Component.empty();
        new Builder(root, values).append(template);
        return root;
    }

    /** Same template, without colours: for the console and Discord. */
    public static String plain(String template, Object... args) {
        Map<String, Object> values = toMap(args);
        StringBuilder out = new StringBuilder();
        appendPlain(out, template, values);
        return out.toString();
    }

    public static Component tr(String lang, String key, Object... args) {
        return format(Lang.get(lang, key), args);
    }

    public static Component tr(ServerPlayer player, String key, Object... args) {
        return tr(Lang.of(player), key, args);
    }

    public static void send(ServerPlayer player, String key, Object... args) {
        player.sendSystemMessage(tr(player, key, args));
    }

    public static void reply(CommandSourceStack source, String key, Object... args) {
        Component message = tr(language(source), key, args);
        source.sendSuccess(() -> message, false);
    }

    public static void fail(CommandSourceStack source, String key, Object... args) {
        source.sendFailure(tr(language(source), key, args));
    }

    public static String language(CommandSourceStack source) {
        ServerPlayer player = source.getPlayer();
        return player != null ? Lang.of(player) : Lang.server();
    }

    /** Every player gets the message in their own language. */
    public static void broadcast(MinecraftServer server, String key, Object... args) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            send(player, key, args);
        }
    }

    /** For messages whose arguments depend on the language too. */
    public static void broadcast(MinecraftServer server, Function<String, Component> message) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            player.sendSystemMessage(message.apply(Lang.of(player)));
        }
    }

    public static Component prefixed(String lang, String key, Object... args) {
        return prefixed(lang, new Msg(key, args));
    }

    public static Component prefixed(String lang, Msg message) {
        return tr(lang, "sora.prefix").copy().append(message.in(lang));
    }

    public static String duration(String lang, long millis) {
        long minutes = TimeUnit.MILLISECONDS.toMinutes(millis);
        if (minutes < 60) {
            return plain(Lang.get(lang, "sora.duration.minutes"), "minutes", minutes);
        }
        if (minutes >= 24 * 60) {
            return plain(Lang.get(lang, "sora.duration.days"), "days", minutes / (24 * 60), "hours", minutes / 60 % 24);
        }
        return plain(Lang.get(lang, "sora.duration.hours"),
                "hours", minutes / 60,
                "minutes", String.format("%02d", minutes % 60));
    }

    private static Map<String, Object> toMap(Object[] args) {
        if (args.length % 2 != 0) {
            throw new IllegalArgumentException("Placeholders must come in name/value pairs");
        }
        Map<String, Object> values = new HashMap<>();
        for (int i = 0; i < args.length; i += 2) {
            values.put((String) args[i], args[i + 1]);
        }
        return values;
    }

    private static void appendPlain(StringBuilder out, String text, Map<String, Object> values) {
        int i = 0;
        while (i < text.length()) {
            char c = text.charAt(i);
            if (c == '&' && i + 1 < text.length() && ChatFormatting.getByCode(text.charAt(i + 1)) != null) {
                i += 2;
                continue;
            }
            if (c == '{') {
                int end = text.indexOf('}', i);
                if (end > i && values.containsKey(text.substring(i + 1, end))) {
                    Object value = values.get(text.substring(i + 1, end));
                    if (value instanceof Component component) {
                        out.append(component.getString());
                    } else {
                        appendPlain(out, String.valueOf(value), Map.of());
                    }
                    i = end + 1;
                    continue;
                }
            }
            out.append(c);
            i++;
        }
    }

    private static final class Builder {
        private final MutableComponent root;
        private final Map<String, Object> values;
        private final StringBuilder pending = new StringBuilder();
        private Style style = Style.EMPTY;

        Builder(MutableComponent root, Map<String, Object> values) {
            this.root = root;
            this.values = values;
        }

        void append(String text) {
            parse(text, true);
            flush();
        }

        private void parse(String text, boolean placeholders) {
            int i = 0;
            while (i < text.length()) {
                char c = text.charAt(i);
                if (c == '&' && i + 1 < text.length()) {
                    ChatFormatting formatting = ChatFormatting.getByCode(text.charAt(i + 1));
                    if (formatting != null) {
                        flush();
                        style = applyCode(style, formatting);
                        i += 2;
                        continue;
                    }
                }
                if (placeholders && c == '{') {
                    int end = text.indexOf('}', i);
                    if (end > i && values.containsKey(text.substring(i + 1, end))) {
                        Object value = values.get(text.substring(i + 1, end));
                        if (value instanceof Component component) {
                            flush();
                            root.append(Component.empty().withStyle(style).append(component));
                        } else {
                            // values may carry their own colour codes, but never placeholders
                            parse(String.valueOf(value), false);
                        }
                        i = end + 1;
                        continue;
                    }
                }
                pending.append(c);
                i++;
            }
        }

        private void flush() {
            if (!pending.isEmpty()) {
                root.append(Component.literal(pending.toString()).withStyle(style));
                pending.setLength(0);
            }
        }

        private static Style applyCode(Style current, ChatFormatting formatting) {
            if (formatting == ChatFormatting.RESET) {
                return Style.EMPTY;
            }
            // like the old chat codes: a colour also clears bold, italic...
            return formatting.isColor() ? Style.EMPTY.withColor(formatting) : current.applyFormat(formatting);
        }
    }
}
