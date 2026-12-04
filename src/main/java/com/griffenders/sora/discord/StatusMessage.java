package com.griffenders.sora.discord;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.griffenders.sora.Sora;
import com.griffenders.sora.config.DiscordConfig;
import com.griffenders.sora.monitor.TickMonitor;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

/**
 * One Discord message showing who is online, edited in place instead of posting a new one
 * every minute. Its id is kept in config/sora/discord-state.json so it survives restarts.
 */
@EventBusSubscriber(modid = Sora.MOD_ID)
public final class StatusMessage {
    private static final int GREEN = 0x3BA55C;
    private static final int RED = 0xED4245;
    private static final long STOP_TIMEOUT_MS = 5000;

    private static CompletableFuture<Void> pending = CompletableFuture.completedFuture(null);
    private static long lastUpdate;

    private StatusMessage() {
    }

    private static boolean enabled() {
        return DiscordConfig.ENABLED.get() && DiscordConfig.STATUS_ENABLED.get();
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        long now = System.currentTimeMillis();
        if (!enabled() || now - lastUpdate < DiscordConfig.STATUS_INTERVAL.get() * 1000L) {
            return;
        }
        lastUpdate = now;
        // a slow answer from Discord: skip this round rather than piling requests up
        if (pending.isDone()) {
            pending = publish(build(event.getServer(), true));
        }
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    static void onServerStopping(ServerStoppingEvent event) {
        if (enabled()) {
            // after the update still on its way, if any: the first one may not have saved its message id yet
            JsonObject payload = build(event.getServer(), false);
            pending = pending.handle((result, error) -> null).thenCompose(ignored -> publish(payload));
        }
    }

    // players are only disconnected after ServerStoppingEvent: their "left" messages come later
    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        if (DiscordConfig.ENABLED.get()) {
            Webhook.flush(STOP_TIMEOUT_MS);
        }
    }

    private static CompletableFuture<Void> publish(JsonObject payload) {
        String url = DiscordConfig.statusWebhook();
        if (!Webhook.isValid(url)) {
            return CompletableFuture.completedFuture(null);
        }
        String webhookId = Webhook.id(url).orElse("");
        Optional<String> known = readMessageId(webhookId);

        CompletableFuture<Boolean> edited = known.isPresent()
                ? Webhook.edit(url, known.get(), payload)
                : CompletableFuture.completedFuture(false);
        return edited.thenCompose(ok -> ok
                ? CompletableFuture.<Void>completedFuture(null)
                : Webhook.send(url, payload).thenAccept(id -> id.ifPresent(messageId -> writeMessageId(webhookId, messageId))));
    }

    private static JsonObject build(MinecraftServer server, boolean online) {
        JsonObject embed = new JsonObject();
        embed.addProperty("title", DiscordConfig.SERVER_NAME.get());
        embed.addProperty("color", online ? GREEN : RED);
        embed.addProperty("timestamp", Instant.now().toString());

        JsonArray fields = new JsonArray();
        if (online) {
            embed.addProperty("description", DiscordRelay.text("sora.discord.status.online",
                    "count", server.getPlayerCount(),
                    "max", server.getMaxPlayers()));
            String names = server.getPlayerList().getPlayers().stream()
                    .map(ServerPlayer::getGameProfile)
                    .map(profile -> DiscordRelay.escape(profile.getName()))
                    .sorted(String.CASE_INSENSITIVE_ORDER)
                    .collect(Collectors.joining(", "));
            fields.add(field(DiscordRelay.text("sora.discord.status.players"),
                    names.isEmpty() ? DiscordRelay.text("sora.discord.status.nobody") : names, false));
            fields.add(field("TPS", TickMonitor.format(TickMonitor.tps(server)), true));
        } else {
            embed.addProperty("description", DiscordRelay.text("sora.discord.status.offline"));
        }
        String address = DiscordConfig.SERVER_ADDRESS.get().trim();
        if (!address.isEmpty()) {
            fields.add(field(DiscordRelay.text("sora.discord.status.address"), "`" + address + "`", true));
        }
        embed.add("fields", fields);
        return DiscordRelay.embedMessage(embed);
    }

    private static JsonObject field(String name, String value, boolean inline) {
        JsonObject field = new JsonObject();
        field.addProperty("name", name);
        field.addProperty("value", value.length() > 1024 ? value.substring(0, 1021) + "..." : value);
        field.addProperty("inline", inline);
        return field;
    }

    private static Path stateFile() {
        return Sora.configDir().resolve("discord-state.json");
    }

    private static Optional<String> readMessageId(String webhookId) {
        try {
            JsonObject state = JsonParser.parseString(Files.readString(stateFile(), StandardCharsets.UTF_8)).getAsJsonObject();
            if (webhookId.equals(state.get("status_webhook").getAsString())) {
                return Optional.of(state.get("status_message").getAsString());
            }
        } catch (IOException | RuntimeException ignored) {
            // no message yet, or the file was edited: a new message will be posted
        }
        return Optional.empty();
    }

    private static void writeMessageId(String webhookId, String messageId) {
        JsonObject state = new JsonObject();
        state.addProperty("status_webhook", webhookId);
        state.addProperty("status_message", messageId);
        try {
            Files.writeString(stateFile(), state.toString(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            Sora.LOGGER.warn("Could not save the Discord status message id", e);
        }
    }
}
