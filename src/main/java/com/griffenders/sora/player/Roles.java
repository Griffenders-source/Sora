package com.griffenders.sora.player;

import com.griffenders.sora.text.Lang;
import com.griffenders.sora.util.JsonConfig;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Roles such as Admin, Moderator or VIP: a prefix and a colour for the name, and Sora
 * permissions. A permission mod still decides for everything a role says nothing about.
 */
public final class Roles {
    public static class Role {
        public String id;
        public Map<String, String> name;
        /** Before the name, e.g. "&c[Admin] ". */
        public String prefix = "";
        /** Colour codes for the name itself, e.g. "&c". */
        public String nameColor = "";
        /** When a player has several roles, the highest one is shown and decides first. */
        public int priority = 0;
        /**
         * Permission nodes: sora.command.nick, sora.command.* for a whole group, * for all.
         * A leading - takes one away: -sora.command.tps.
         */
        public List<String> permissions = List.of();

        public Role() {
        }

        Role(String id, String english, String french, String prefix, String nameColor, int priority, String... permissions) {
            this.id = id;
            this.name = Lang.texts(english, french);
            this.prefix = prefix;
            this.nameColor = nameColor;
            this.priority = priority;
            this.permissions = List.of(permissions);
        }

        public String name(String lang) {
            return Lang.pick(name, lang, id);
        }
    }

    public static class Settings {
        /** Given to every player on top of their own roles. Empty: none. */
        public String defaultRole = "";
        public List<Role> roles = List.of(
                new Role("admin", "&cAdmin", "&cAdmin", "&c[Admin] ", "&c", 100, "*"),
                new Role("moderator", "&9Moderator", "&9Modérateur", "&9[Modo] ", "&9", 50,
                        "sora.command.*", "sora.lag_alerts", "sora.nick.colors"),
                new Role("vip", "&6VIP", "&6VIP", "&6[VIP] ", "&6", 10, "sora.command.nick", "sora.nick.colors"));
    }

    private static Settings settings = new Settings();

    private Roles() {
    }

    public static void reload() {
        settings = JsonConfig.load("roles.json", Settings.class, Settings::new);
    }

    public static List<Role> all() {
        return settings.roles;
    }

    public static Optional<Role> byId(String id) {
        return settings.roles.stream().filter(r -> id.equals(r.id)).findFirst();
    }

    /** The player's roles, highest priority first. */
    public static List<Role> of(ServerPlayer player) {
        Set<String> ids = new LinkedHashSet<>(IdentityData.get(player.server).roles.getOrDefault(player.getUUID(), Set.of()));
        if (!settings.defaultRole.isEmpty()) {
            ids.add(settings.defaultRole);
        }
        List<Role> roles = new ArrayList<>();
        for (String id : ids) {
            byId(id).ifPresent(roles::add);
        }
        roles.sort(Comparator.comparingInt((Role r) -> r.priority).reversed());
        return roles;
    }

    @Nullable
    public static Role shown(ServerPlayer player) {
        List<Role> roles = of(player);
        return roles.isEmpty() ? null : roles.get(0);
    }

    /** What the player's roles say about a node: true, false, or null when none of them mentions it. */
    @Nullable
    public static Boolean decides(ServerPlayer player, String node) {
        for (Role role : of(player)) {
            for (String entry : role.permissions) {
                boolean deny = entry.startsWith("-");
                String pattern = deny ? entry.substring(1) : entry;
                if (matches(pattern, node)) {
                    return !deny;
                }
            }
        }
        return null;
    }

    private static boolean matches(String pattern, String node) {
        if (pattern.equals("*") || pattern.equals(node)) {
            return true;
        }
        return pattern.endsWith(".*") && node.startsWith(pattern.substring(0, pattern.length() - 1));
    }

    public static boolean give(ServerPlayer player, String role) {
        IdentityData data = IdentityData.get(player.server);
        boolean added = data.roles.computeIfAbsent(player.getUUID(), u -> new LinkedHashSet<>()).add(role);
        data.setDirty();
        return added;
    }

    public static boolean take(ServerPlayer player, String role) {
        IdentityData data = IdentityData.get(player.server);
        Set<String> roles = data.roles.get(player.getUUID());
        boolean removed = roles != null && roles.remove(role);
        if (roles != null && roles.isEmpty()) {
            data.roles.remove(player.getUUID());
        }
        data.setDirty();
        return removed;
    }

    static Set<String> ids(UUID player, IdentityData data) {
        return data.roles.getOrDefault(player, Set.of());
    }
}
