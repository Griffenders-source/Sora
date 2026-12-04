package com.griffenders.sora.config;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class DiscordConfig {
    public static final ModConfigSpec SPEC;

    public static final ModConfigSpec.BooleanValue ENABLED;
    public static final ModConfigSpec.ConfigValue<String> CHAT_WEBHOOK;
    public static final ModConfigSpec.ConfigValue<String> EVENTS_WEBHOOK;
    public static final ModConfigSpec.ConfigValue<String> LANGUAGE;
    public static final ModConfigSpec.ConfigValue<String> SERVER_NAME;
    public static final ModConfigSpec.ConfigValue<String> SERVER_ADDRESS;
    public static final ModConfigSpec.ConfigValue<String> AVATAR_URL;
    public static final ModConfigSpec.BooleanValue PLAYER_HEADS;

    public static final ModConfigSpec.BooleanValue CHAT;
    public static final ModConfigSpec.BooleanValue JOIN_LEAVE;
    public static final ModConfigSpec.BooleanValue DEATHS;
    public static final ModConfigSpec.BooleanValue ADVANCEMENTS;
    public static final ModConfigSpec.BooleanValue SERVER_START_STOP;
    public static final ModConfigSpec.BooleanValue LAG;
    public static final ModConfigSpec.BooleanValue EVENTS;
    public static final ModConfigSpec.BooleanValue TITLES;
    public static final ModConfigSpec.BooleanValue SUMMARY;

    public static final ModConfigSpec.BooleanValue STATUS_ENABLED;
    public static final ModConfigSpec.ConfigValue<String> STATUS_WEBHOOK;
    public static final ModConfigSpec.IntValue STATUS_INTERVAL;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();

        ENABLED = b.define("enabled", false);
        CHAT_WEBHOOK = b.comment("Webhook for the in-game chat (Discord: channel settings > Integrations > Webhooks).")
                .define("chat_webhook", "");
        EVENTS_WEBHOOK = b.comment("Webhook for everything else (joins, deaths, advancements...). Empty: uses chat_webhook.")
                .define("events_webhook", "");
        LANGUAGE = b.define("language", "en_us");
        SERVER_NAME = b.define("server_name", "Minecraft server");
        SERVER_ADDRESS = b.comment("Shown in the start message and the status message. Empty: not shown.")
                .define("server_address", "");
        AVATAR_URL = b.comment("Player head image, for chat messages and player cards. {uuid} and {name} are replaced.")
                .define("avatar_url", "https://minotar.net/helm/{uuid}/64.png");
        PLAYER_HEADS = b.comment("Show joins, leaves, deaths and advancements in a small card with the player's head.")
                .define("player_heads", true);

        b.push("relay");
        CHAT = b.define("chat", true);
        JOIN_LEAVE = b.define("join_leave", true);
        DEATHS = b.define("deaths", true);
        ADVANCEMENTS = b.define("advancements", true);
        SERVER_START_STOP = b.define("server_start_stop", true);
        LAG = b.define("lag_alerts", true);
        EVENTS = b.comment("Events, daily challenge, treasure hunt and anniversaries.").define("events", true);
        TITLES = b.comment("New titles.").define("titles", true);
        SUMMARY = b.define("weekly_summary", true);
        b.pop();

        b.comment("A message kept up to date with the players online and the TPS.").push("status_message");
        STATUS_ENABLED = b.define("enabled", false);
        STATUS_WEBHOOK = b.comment("Empty: uses events_webhook.").define("webhook", "");
        STATUS_INTERVAL = b.defineInRange("update_interval_seconds", 60, 30, 3600);
        b.pop();

        SPEC = b.build();
    }

    private DiscordConfig() {
    }

    public static String eventsWebhook() {
        String url = EVENTS_WEBHOOK.get();
        return url.isBlank() ? CHAT_WEBHOOK.get() : url;
    }

    public static String statusWebhook() {
        String url = STATUS_WEBHOOK.get();
        return url.isBlank() ? eventsWebhook() : url;
    }
}
