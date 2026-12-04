package com.griffenders.sora.text;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.function.Function;

/**
 * A message that is translated late, once we know who reads it. Arguments can be other
 * messages, translated in the same language.
 */
public record Msg(String key, Object... args) {
    public static final Msg NONE = new Msg("");

    /** An argument that depends on the reader's language, like a name written in a config file. */
    public static Object localized(Function<String, ?> text) {
        return new Localized(text);
    }

    private record Localized(Function<String, ?> text) {
    }

    public boolean isEmpty() {
        return key.isEmpty();
    }

    public Component in(ServerPlayer player) {
        return in(Lang.of(player));
    }

    public Component in(String lang) {
        return isEmpty() ? Component.empty() : Texts.tr(lang, key, resolve(lang, false));
    }

    public String plain(String lang) {
        return isEmpty() ? "" : Texts.plain(Lang.get(lang, key), resolve(lang, true));
    }

    private Object[] resolve(String lang, boolean plain) {
        Object[] resolved = args.clone();
        for (int i = 0; i < resolved.length; i++) {
            Object value = resolved[i];
            if (value instanceof Localized localized) {
                value = localized.text().apply(lang);
                // formatted on its own, so its colours don't run into the rest of the message
                if (value instanceof String text) {
                    value = Texts.format(text);
                }
            }
            if (value instanceof Msg msg) {
                value = plain ? msg.plain(lang) : msg.in(lang);
            }
            resolved[i] = value;
        }
        return resolved;
    }
}
