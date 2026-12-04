package com.griffenders.sora.discord;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.griffenders.sora.Sora;
import com.griffenders.sora.config.DiscordConfig;
import com.griffenders.sora.monitor.TickMonitor;
import com.griffenders.sora.text.Lang;
import com.griffenders.sora.text.Texts;
import net.minecraft.advancements.DisplayInfo;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.level.GameRules;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.event.ServerChatEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.AdvancementEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/** Sends what happens on the server to Discord. Nothing comes back: webhooks only post. */
@EventBusSubscriber(modid = Sora.MOD_ID)
public final class DiscordRelay {
    private static final long MIN_SESSION_SHOWN_MS = TimeUnit.MINUTES.toMillis(1);
    private static final int JOIN_COLOR = 0x57F287;
    private static final int LEAVE_COLOR = 0x99AAB5;
    private static final int DEATH_COLOR = 0xED4245;
    private static final int ADVANCEMENT_COLOR = 0xFEE75C;
    private static final int TITLE_COLOR = 0xEB459E;
    private static final int SUMMARY_COLOR = 0x5865F2;

    private static final Map<UUID, Long> joinedAt = new HashMap<>();

    private DiscordRelay() {
    }

    static boolean enabled(ModConfigSpec.BooleanValue toggle) {
        return DiscordConfig.ENABLED.get() && toggle.get();
    }

    public static String lang() {
        return DiscordConfig.LANGUAGE.get();
    }

    static String text(String key, Object... args) {
        return Texts.plain(Lang.get(lang(), key), args);
    }

    /** Player names and chat can contain *, _ or ~, which Discord would turn into formatting. */
    static String escape(String text) {
        StringBuilder out = new StringBuilder(text.length());
        for (char c : text.toCharArray()) {
            if ("\\*_~`|>#-".indexOf(c) >= 0) {
                out.append('\\');
            }
            out.append(c);
        }
        return out.toString();
    }

    static JsonObject message(String content) {
        JsonObject payload = new JsonObject();
        payload.addProperty("content", content.length() > 2000 ? content.substring(0, 1997) + "..." : content);
        JsonObject mentions = new JsonObject();
        mentions.add("parse", new JsonArray());
        payload.add("allowed_mentions", mentions);
        return payload;
    }

    static JsonObject embedMessage(JsonObject embed) {
        JsonArray embeds = new JsonArray();
        embeds.add(embed);
        JsonObject payload = message("");
        payload.add("embeds", embeds);
        return payload;
    }

    static String avatar(ServerPlayer player) {
        String name = player.getGameProfile().getName();
        return DiscordConfig.AVATAR_URL.get()
                .replace("{uuid}", player.getUUID().toString().replace("-", ""))
                .replace("{name}", name);
    }

    private static void announce(String content) {
        Webhook.send(DiscordConfig.eventsWebhook(), message(content));
    }

    /** Message about one player: shown in a small card with their head when player_heads is on. */
    private static void announce(String content, ServerPlayer player, int color) {
        if (!DiscordConfig.PLAYER_HEADS.get()) {
            announce(content);
            return;
        }
        JsonObject thumbnail = new JsonObject();
        thumbnail.addProperty("url", avatar(player));
        JsonObject embed = new JsonObject();
        embed.addProperty("description", content);
        embed.addProperty("color", color);
        embed.add("thumbnail", thumbnail);
        Webhook.send(DiscordConfig.eventsWebhook(), embedMessage(embed));
    }

    @SubscribeEvent
    static void onServerStarted(ServerStartedEvent event) {
        joinedAt.clear();
        if (DiscordConfig.ENABLED.get() && !Webhook.isValid(DiscordConfig.CHAT_WEBHOOK.get()) && !Webhook.isValid(DiscordConfig.eventsWebhook())) {
            Sora.LOGGER.warn("Discord is enabled but no valid webhook URL is set in config/sora/discord.toml");
        }
        if (enabled(DiscordConfig.SERVER_START_STOP)) {
            String address = DiscordConfig.SERVER_ADDRESS.get().trim();
            announce(address.isEmpty()
                    ? text("sora.discord.started")
                    : text("sora.discord.started_address", "address", address));
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    static void onServerStopping(ServerStoppingEvent event) {
        if (enabled(DiscordConfig.SERVER_START_STOP)) {
            announce(text("sora.discord.stopped"));
        }
    }

    @SubscribeEvent
    static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        joinedAt.put(player.getUUID(), System.currentTimeMillis());
        if (enabled(DiscordConfig.JOIN_LEAVE)) {
            // vanilla counts disconnections: zero means this is the very first visit
            boolean first = player.getStats().getValue(Stats.CUSTOM.get(Stats.LEAVE_GAME)) == 0;
            announce(text(first ? "sora.discord.first_join" : "sora.discord.join", "player", escape(player.getGameProfile().getName())),
                    player, JOIN_COLOR);
        }
    }

    @SubscribeEvent
    static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        Long since = joinedAt.remove(player.getUUID());
        if (enabled(DiscordConfig.JOIN_LEAVE)) {
            String name = escape(player.getGameProfile().getName());
            long session = since != null ? System.currentTimeMillis() - since : 0;
            announce(session >= MIN_SESSION_SHOWN_MS
                    ? text("sora.discord.leave_session", "player", name, "duration", Texts.duration(lang(), session))
                    : text("sora.discord.leave", "player", name), player, LEAVE_COLOR);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onChat(ServerChatEvent event) {
        if (!enabled(DiscordConfig.CHAT)) {
            return;
        }
        ServerPlayer player = event.getPlayer();
        String name = player.getGameProfile().getName();
        JsonObject payload = message(escape(event.getRawText()));
        payload.addProperty("username", name);
        payload.addProperty("avatar_url", avatar(player));
        Webhook.send(DiscordConfig.CHAT_WEBHOOK.get(), payload);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onDeath(LivingDeathEvent event) {
        if (!enabled(DiscordConfig.DEATHS) || !(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        if (!player.level().getGameRules().getBoolean(GameRules.RULE_SHOWDEATHMESSAGES)) {
            return;
        }
        String message = Lang.render(player.getCombatTracker().getDeathMessage(), lang());
        announce(text("sora.discord.death", "message", escape(message)), player, DEATH_COLOR);
    }

    @SubscribeEvent
    static void onAdvancement(AdvancementEvent.AdvancementEarnEvent event) {
        if (!enabled(DiscordConfig.ADVANCEMENTS) || !(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        if (!player.level().getGameRules().getBoolean(GameRules.RULE_ANNOUNCE_ADVANCEMENTS)) {
            return;
        }
        DisplayInfo display = event.getAdvancement().value().display().orElse(null);
        if (display == null || !display.shouldAnnounceChat()) {
            return;
        }
        String type = display.getType().name().toLowerCase(Locale.ROOT);
        announce(text("sora.discord.advancement." + type,
                "player", escape(player.getGameProfile().getName()),
                "advancement", escape(Lang.render(display.getTitle(), lang()))), player, ADVANCEMENT_COLOR);
    }

    /** Events, challenge and treasure news, already written in the Discord language. */
    public static void event(String content) {
        if (enabled(DiscordConfig.EVENTS)) {
            announce(content);
        }
    }

    public static void event(String content, ServerPlayer player) {
        if (enabled(DiscordConfig.EVENTS)) {
            announce(content, player, ADVANCEMENT_COLOR);
        }
    }

    public static void title(String content, ServerPlayer player) {
        if (enabled(DiscordConfig.TITLES)) {
            announce(content, player, TITLE_COLOR);
        }
    }

    public static void summary(String title, String body) {
        if (!enabled(DiscordConfig.SUMMARY)) {
            return;
        }
        JsonObject embed = new JsonObject();
        embed.addProperty("title", title);
        embed.addProperty("description", body);
        embed.addProperty("color", SUMMARY_COLOR);
        Webhook.send(DiscordConfig.eventsWebhook(), embedMessage(embed));
    }

    public static void lag(double tps, double mspt, boolean recovered) {
        if (enabled(DiscordConfig.LAG)) {
            announce(text(recovered ? "sora.discord.lag_recovered" : "sora.discord.lag",
                    "tps", TickMonitor.format(tps),
                    "mspt", TickMonitor.format(mspt)));
        }
    }
}
