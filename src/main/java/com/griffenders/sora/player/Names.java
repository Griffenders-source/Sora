package com.griffenders.sora.player;

import com.griffenders.sora.Sora;
import com.griffenders.sora.config.SoraConfig;
import com.griffenders.sora.stats.StatsData;
import com.griffenders.sora.text.Texts;
import com.griffenders.sora.title.Titles;
import com.griffenders.sora.util.JsonConfig;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

/**
 * How a player's name looks in chat and in the player list: role, title and nickname, in an
 * order the admin picks.
 */
@EventBusSubscriber(modid = Sora.MOD_ID)
public final class Names {
    private static final Pattern COLOR_CODES = Pattern.compile("&[0-9a-fk-or]");

    public static class Settings {
        /** {role}, {title} and {name}, with colour codes if wanted. */
        public String chatFormat = "{role}{title}{name}";
        public String tabFormat = "{role}{title}{name}";
        public boolean nicknames = true;
        public int minLength = 3;
        /** Not counting colour codes. */
        public int maxLength = 16;
        /** Characters allowed in a nickname, as a regular expression. */
        public String allowed = "[\\p{L}\\p{N}_ .'-]+";
        /** Hovering a nickname shows the real name, so everyone can still tell who is who. */
        public boolean realNameOnHover = true;
        /** Sora's own messages (announcements, Discord) use the nickname too. */
        public boolean nicknamesEverywhere = true;
    }

    private static Settings settings = new Settings();

    private Names() {
    }

    public static void reload() {
        settings = JsonConfig.load("names.json", Settings.class, Settings::new);
    }

    public static boolean nicknamesEnabled() {
        return settings.nicknames;
    }

    @Nullable
    public static String nickname(ServerPlayer player) {
        return settings.nicknames ? IdentityData.get(player.server).nicknames.get(player.getUUID()) : null;
    }

    /** The name to show in Sora's messages: the nickname without colours, or the real name. */
    public static String of(ServerPlayer player) {
        String nick = settings.nicknamesEverywhere ? nickname(player) : null;
        return nick != null ? strip(nick) : player.getGameProfile().getName();
    }

    public static String strip(String text) {
        return COLOR_CODES.matcher(text).replaceAll("");
    }

    /**
     * Why the nickname can't be used, as a text key, or empty when it can. Colour codes are
     * removed first if the player may not use them.
     */
    public static Optional<String> problem(ServerPlayer player, String nick, boolean colors) {
        String plain = strip(nick);
        if (!colors && !plain.equals(nick)) {
            return Optional.of("sora.nick.no_colors");
        }
        if (plain.length() < settings.minLength || plain.length() > settings.maxLength) {
            return Optional.of("sora.nick.length");
        }
        try {
            if (!plain.matches(settings.allowed)) {
                return Optional.of("sora.nick.characters");
            }
        } catch (PatternSyntaxException e) {
            Sora.LOGGER.warn("names.json: 'allowed' is not a valid regular expression: {}", e.getMessage());
        }
        String lower = plain.toLowerCase(Locale.ROOT);
        MinecraftServer server = player.server;
        // nobody may take the name, real or nick, of someone else
        boolean taken = StatsData.get(server).all().entrySet().stream()
                .anyMatch(e -> !e.getKey().equals(player.getUUID()) && e.getValue().name().toLowerCase(Locale.ROOT).equals(lower));
        for (Map.Entry<UUID, String> e : IdentityData.get(server).nicknames.entrySet()) {
            taken |= !e.getKey().equals(player.getUUID()) && strip(e.getValue()).toLowerCase(Locale.ROOT).equals(lower);
        }
        return taken ? Optional.of("sora.nick.taken") : Optional.empty();
    }

    public static void setNickname(ServerPlayer player, @Nullable String nick) {
        IdentityData data = IdentityData.get(player.server);
        if (nick == null) {
            data.nicknames.remove(player.getUUID());
        } else {
            data.nicknames.put(player.getUUID(), nick);
        }
        data.setDirty();
        refresh(player);
    }

    public static void refresh(ServerPlayer player) {
        player.refreshDisplayName();
        player.refreshTabListName();
    }

    /** Null when there is nothing to change, so other mods' changes to the name stay. */
    @Nullable
    private static Component build(ServerPlayer player, String format, boolean withTitle, Component current) {
        Roles.Role role = Roles.shown(player);
        String nick = nickname(player);
        Optional<MutableComponent> titlePrefix = withTitle ? Titles.prefix(player) : Optional.empty();
        if (role == null && nick == null && titlePrefix.isEmpty()) {
            return null;
        }
        String real = player.getGameProfile().getName();
        String color = role != null ? role.nameColor : "";
        MutableComponent name = nick == null && color.isEmpty() ? current.copy() : Texts.format(color + (nick != null ? nick : real)).copy();
        if (nick != null && settings.realNameOnHover) {
            name.withStyle(s -> s.withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.literal(real))));
        }
        Component title = titlePrefix.map(c -> (Component) c).orElse(Component.empty());
        Component prefix = role != null ? Texts.format(role.prefix) : Component.empty();
        return Texts.format(format, "role", prefix, "title", title, "name", name);
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    static void onNameFormat(PlayerEvent.NameFormat event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            Component name = build(player, settings.chatFormat, SoraConfig.TITLES_IN_CHAT.get(), event.getDisplayname());
            if (name != null) {
                event.setDisplayname(name);
            }
        }
    }

    // before the AFK tag, which is added to whatever name is there
    @SubscribeEvent(priority = EventPriority.HIGH)
    static void onTabListName(PlayerEvent.TabListNameFormat event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            Component current = event.getDisplayName() != null ? event.getDisplayName() : Component.literal(player.getGameProfile().getName());
            Component name = build(player, settings.tabFormat, SoraConfig.TITLES_IN_TAB.get(), current);
            if (name != null) {
                event.setDisplayName(name);
            }
        }
    }
}
