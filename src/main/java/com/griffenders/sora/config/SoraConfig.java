package com.griffenders.sora.config;

import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.List;

public final class SoraConfig {
    public static final ModConfigSpec SPEC;

    public static final ModConfigSpec.ConfigValue<String> LANGUAGE;
    public static final ModConfigSpec.BooleanValue USE_CLIENT_LANGUAGE;

    public static final ModConfigSpec.BooleanValue STATS_ENABLED;

    public static final ModConfigSpec.BooleanValue STATS_COMMAND;
    public static final ModConfigSpec.BooleanValue LEADERBOARD_COMMAND;
    public static final ModConfigSpec.BooleanValue SEEN_COMMAND;
    public static final ModConfigSpec.IntValue LEADERBOARD_SIZE;
    public static final ModConfigSpec.BooleanValue TPS_COMMAND;
    public static final ModConfigSpec.BooleanValue MAP_COMMAND;
    public static final ModConfigSpec.ConfigValue<String> MAP_URL;
    public static final ModConfigSpec.IntValue PLAYER_COMMAND_LEVEL;
    public static final ModConfigSpec.IntValue ADMIN_COMMAND_LEVEL;

    public static final ModConfigSpec.BooleanValue EVENTS_ENABLED;
    public static final ModConfigSpec.IntValue EVENT_PAUSE_MIN;
    public static final ModConfigSpec.IntValue EVENT_PAUSE_MAX;
    public static final ModConfigSpec.IntValue EVENT_MIN_ONLINE;
    public static final ModConfigSpec.IntValue EVENT_AVERAGE_WAIT;
    public static final ModConfigSpec.BooleanValue EVENT_BOSS_BAR;
    public static final ModConfigSpec.BooleanValue EVENT_SOUND;
    public static final ModConfigSpec.BooleanValue EVENT_REQUIREMENTS;
    public static final ModConfigSpec.BooleanValue CHALLENGE_ENABLED;
    public static final ModConfigSpec.BooleanValue TREASURE_ENABLED;

    public static final ModConfigSpec.BooleanValue TITLES_ENABLED;
    public static final ModConfigSpec.BooleanValue TITLES_IN_CHAT;
    public static final ModConfigSpec.BooleanValue TITLES_IN_TAB;
    public static final ModConfigSpec.BooleanValue TITLES_ANNOUNCE;

    public static final ModConfigSpec.BooleanValue SUMMARY_ENABLED;
    public static final ModConfigSpec.ConfigValue<String> SUMMARY_DAY;
    public static final ModConfigSpec.IntValue SUMMARY_HOUR;
    public static final ModConfigSpec.BooleanValue SUMMARY_ON_JOIN;
    public static final ModConfigSpec.DoubleValue SCORE_HOUR;
    public static final ModConfigSpec.DoubleValue SCORE_QUEST;
    public static final ModConfigSpec.DoubleValue SCORE_ADVANCEMENT;
    public static final ModConfigSpec.DoubleValue SCORE_CHALLENGE;
    public static final ModConfigSpec.DoubleValue SCORE_TREASURE;

    public static final ModConfigSpec.BooleanValue WELCOME_FIRST;
    public static final ModConfigSpec.BooleanValue WELCOME_BACK;
    public static final ModConfigSpec.BooleanValue WELCOME_ANNOUNCE;
    public static final ModConfigSpec.BooleanValue DEATH_POSITION;
    public static final ModConfigSpec.IntValue GRAVE_MINUTES;
    public static final ModConfigSpec.BooleanValue ANNIVERSARY;

    public static final ModConfigSpec.BooleanValue AFK_ENABLED;
    public static final ModConfigSpec.IntValue AFK_MINUTES;
    public static final ModConfigSpec.BooleanValue AFK_TAB_TAG;
    public static final ModConfigSpec.BooleanValue AFK_PAUSE_PLAYTIME;
    public static final ModConfigSpec.BooleanValue AFK_ANNOUNCE;

    public static final ModConfigSpec.BooleanValue CHAT_COMMANDS;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> CHAT_COMMAND_ALIASES;

    public static final ModConfigSpec.BooleanValue MAP_PLACES;
    public static final ModConfigSpec.BooleanValue MAP_EVENTS;

    public static final ModConfigSpec.BooleanValue GOALS_ENABLED;
    public static final ModConfigSpec.BooleanValue GOALS_BOSS_BAR;
    public static final ModConfigSpec.BooleanValue BOARDS_ENABLED;
    public static final ModConfigSpec.IntValue BOARDS_UPDATE_SECONDS;
    public static final ModConfigSpec.IntValue BOARDS_SIZE;
    public static final ModConfigSpec.BooleanValue HOLIDAYS_ENABLED;
    public static final ModConfigSpec.BooleanValue BOUNTIES_ENABLED;
    public static final ModConfigSpec.BooleanValue HUNT_ENABLED;
    public static final ModConfigSpec.BooleanValue PARTICLES_ENABLED;
    public static final ModConfigSpec.BooleanValue CHEST_MENUS;

    public static final ModConfigSpec.BooleanValue LAG_ALERT;
    public static final ModConfigSpec.DoubleValue LAG_TPS;
    public static final ModConfigSpec.DoubleValue LAG_RECOVERY_TPS;
    public static final ModConfigSpec.IntValue LAG_CHECK_SECONDS;
    public static final ModConfigSpec.IntValue LAG_CHECKS_BEFORE_ALERT;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();

        b.push("general");
        LANGUAGE = b.comment("Language used for server-wide messages and the console, e.g. en_us or fr_fr.")
                .define("language", "en_us");
        USE_CLIENT_LANGUAGE = b.comment("Answer each player in the language of their game when Sora has it.")
                .define("use_client_language", true);
        b.pop();

        b.push("stats");
        STATS_ENABLED = b.comment("Track playtime, deaths, advancements and sessions for every player.")
                .define("enabled", true);
        b.pop();

        b.comment("Changes to enabled commands apply after a server restart or /reload.").push("commands");
        STATS_COMMAND = b.define("stats", true);
        LEADERBOARD_COMMAND = b.define("leaderboard", true);
        SEEN_COMMAND = b.comment("/seen <player>: when they were last online.").define("seen", true);
        LEADERBOARD_SIZE = b.comment("Number of players shown by /leaderboard.")
                .defineInRange("leaderboard_size", 5, 1, 20);
        TPS_COMMAND = b.define("tps", true);
        MAP_COMMAND = b.define("map", true);
        MAP_URL = b.comment("Web map address shown by /map (BlueMap, Dynmap, squaremap...). Empty: /map says there is no map.")
                .define("map_url", "");
        PLAYER_COMMAND_LEVEL = b.comment("Operator level needed for player commands when no permission mod is installed. 0 = everyone.")
                .defineInRange("player_level", 0, 0, 4);
        ADMIN_COMMAND_LEVEL = b.comment("Operator level needed for /sora and to receive lag alerts.")
                .defineInRange("admin_level", 2, 0, 4);
        b.pop();

        b.comment("Random events. Each event has its own file in config/sora/events/.").push("events");
        EVENTS_ENABLED = b.comment("Start events at random. Admins can still start one with /sora event start.")
                .define("enabled", true);
        EVENT_PAUSE_MIN = b.comment("Pause after an event before the next one can start, in minutes.")
                .defineInRange("min_pause_minutes", 120, 0, 10080);
        EVENT_PAUSE_MAX = b.defineInRange("max_pause_minutes", 240, 0, 10080);
        EVENT_MIN_ONLINE = b.comment("Someone must have been playing for this long before an event starts.")
                .defineInRange("min_online_minutes", 15, 0, 1440);
        EVENT_AVERAGE_WAIT = b.comment("Once all the conditions are met, average wait before the event starts.")
                .defineInRange("average_wait_minutes", 20, 1, 1440);
        EVENT_BOSS_BAR = b.comment("Show a boss bar with the time left.").define("boss_bar", true);
        EVENT_SOUND = b.comment("Play a sound when an event starts.").define("sound", true);
        EVENT_REQUIREMENTS = b.comment("Each event waits for its min_players, min_world_days and min_server_level (set in its own file).",
                        "Off: any event can happen from the first day, with a single player.")
                .define("requirements", true);
        b.pop();

        b.comment("Daily challenge. The list is in config/sora/challenges.json.").push("challenge");
        CHALLENGE_ENABLED = b.define("enabled", true);
        b.pop();

        b.comment("Weekly treasure hunt. Settings in config/sora/treasure.json.").push("treasure");
        TREASURE_ENABLED = b.define("enabled", true);
        b.pop();

        b.comment("Titles shown before player names. Tiers and conditions are in config/sora/titles.json.").push("titles");
        TITLES_ENABLED = b.define("enabled", true);
        TITLES_IN_CHAT = b.comment("In chat, death messages and the like.").define("in_chat", true);
        TITLES_IN_TAB = b.comment("In the player list (Tab).").define("in_tab_list", true);
        TITLES_ANNOUNCE = b.comment("Tell everyone when a player reaches a new title.").define("announce", true);
        b.pop();

        b.comment("Weekly summary, in game and on Discord.").push("summary");
        SUMMARY_ENABLED = b.define("enabled", true);
        SUMMARY_DAY = b.comment("MONDAY to SUNDAY.").define("day", "SUNDAY");
        SUMMARY_HOUR = b.comment("Hour of the day, server time.").defineInRange("hour", 20, 0, 23);
        SUMMARY_ON_JOIN = b.comment("Players who missed it see it when they next join, for a week.")
                .define("show_on_join", true);
        SCORE_HOUR = b.comment("Points used to pick the player of the week.")
                .defineInRange("score_per_hour", 1.0, 0.0, 1000.0);
        SCORE_QUEST = b.comment("Quests need FTB Quests.").defineInRange("score_per_quest", 2.0, 0.0, 1000.0);
        SCORE_ADVANCEMENT = b.defineInRange("score_per_advancement", 1.0, 0.0, 1000.0);
        SCORE_CHALLENGE = b.defineInRange("score_per_challenge", 3.0, 0.0, 1000.0);
        SCORE_TREASURE = b.defineInRange("score_per_treasure", 5.0, 0.0, 1000.0);
        b.pop();

        b.comment("Texts can be changed in config/sora/lang/.").push("welcome");
        WELCOME_FIRST = b.comment("Private message on a player's very first visit.").define("first_join", true);
        WELCOME_BACK = b.comment("Private message on the following visits.").define("returning", true);
        WELCOME_ANNOUNCE = b.comment("Tell the others when someone joins for the first time.").define("announce_new_players", true);
        b.pop();

        b.push("players");
        DEATH_POSITION = b.comment("Send players the position where they died, privately.").define("death_position", true);
        GRAVE_MINUTES = b.comment("The player's name floats where they died, for this many minutes or until they come back",
                        "for their things. 0: never.")
                .defineInRange("grave_marker_minutes", 10, 0, 1440);
        ANNIVERSARY = b.comment("Celebrate each year since a player first joined.").define("anniversary", true);
        b.pop();

        b.push("afk");
        AFK_ENABLED = b.define("enabled", true);
        AFK_MINUTES = b.comment("Minutes without looking around, chatting or using a command.")
                .defineInRange("minutes", 5, 1, 120);
        AFK_TAB_TAG = b.comment("Show [AFK] in the player list.").define("tab_tag", true);
        AFK_PAUSE_PLAYTIME = b.comment("AFK time does not count as playtime.").define("pause_playtime", true);
        AFK_ANNOUNCE = b.comment("Tell everyone when a player goes AFK and comes back.").define("announce", false);
        b.pop();

        b.comment("Chat shortcuts like !stats, for players used to a Discord bot. The message is not shown in chat.")
                .push("chat_commands");
        CHAT_COMMANDS = b.define("enabled", false);
        CHAT_COMMAND_ALIASES = b.comment("\"!shortcut=command\". Whatever follows the shortcut is passed on. @help lists the shortcuts.")
                .defineListAllowEmpty("aliases", List.of(
                        "!help=@help", "!stats=stats", "!leaderboard=leaderboard", "!tps=tps", "!map=map",
                        "!event=event", "!challenge=challenge", "!treasure=treasure", "!rank=rank", "!places=places list"),
                        () -> "!shortcut=command", o -> o instanceof String s && s.startsWith("!") && s.indexOf('=') > 1);
        b.pop();

        b.comment("Markers on BlueMap, when it is installed.").push("map_markers");
        MAP_PLACES = b.comment("/places add|remove|list to mark places on the map.").define("places", true);
        MAP_EVENTS = b.comment("Show where the current event is (merchant, cursed dungeon...).").define("events", true);
        b.pop();

        b.comment("Community goals: the whole server works towards one goal. List in config/sora/goals.json.").push("goals");
        GOALS_ENABLED = b.define("enabled", true);
        GOALS_BOSS_BAR = b.comment("Show the progress in a boss bar.").define("boss_bar", true);
        b.pop();

        b.comment("Floating leaderboards placed with /sora board.").push("boards");
        BOARDS_ENABLED = b.define("enabled", true);
        BOARDS_UPDATE_SECONDS = b.defineInRange("update_seconds", 60, 10, 3600);
        BOARDS_SIZE = b.comment("Players shown on each board.").defineInRange("size", 10, 1, 20);
        b.pop();

        b.comment("Holidays from the real calendar. Dates and bonuses in config/sora/holidays.json.").push("holidays");
        HOLIDAYS_ENABLED = b.define("enabled", true);
        b.pop();

        b.comment("Weekly bounties. Contracts in config/sora/bounties.json.").push("bounties");
        BOUNTIES_ENABLED = b.define("enabled", true);
        b.pop();

        b.comment("Treasure hunt in several steps, each chest holding the clue to the next one. Settings in config/sora/hunt.json.")
                .push("hunt");
        HUNT_ENABLED = b.define("enabled", true);
        b.pop();

        b.comment("Particle effects players can wear with /particles. Effects in config/sora/particles.json.")
                .push("particles");
        PARTICLES_ENABLED = b.define("enabled", true);
        b.pop();

        CHEST_MENUS = b.comment("/particles, /leaderboard, /bounty and /goal open a chest to click in, instead of a list in chat.")
                .define("chest_menus", true);

        b.push("lag_alert");
        LAG_ALERT = b.comment("Warn admins (in game and on Discord) when the server can't keep up.")
                .define("enabled", true);
        LAG_TPS = b.comment("An alert is sent below this TPS.")
                .defineInRange("tps_threshold", 15.0, 1.0, 20.0);
        LAG_RECOVERY_TPS = b.comment("Back to normal above this TPS.")
                .defineInRange("recovery_tps", 18.0, 1.0, 20.0);
        LAG_CHECK_SECONDS = b.defineInRange("check_interval_seconds", 60, 10, 3600);
        LAG_CHECKS_BEFORE_ALERT = b.comment("Low checks in a row before alerting, so a single spike is ignored.")
                .defineInRange("checks_before_alert", 2, 1, 20);
        b.pop();

        SPEC = b.build();
    }

    private SoraConfig() {
    }
}
