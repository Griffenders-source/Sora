package com.griffenders.sora.progress;

import com.griffenders.sora.Announcements;
import com.griffenders.sora.text.Lang;
import com.griffenders.sora.text.Msg;
import com.griffenders.sora.text.Texts;
import com.griffenders.sora.util.ConsoleCommands;
import com.griffenders.sora.util.JsonConfig;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.List;
import java.util.Map;

/**
 * The server levels up with what its players do together: goals reached, bosses beaten, arena
 * waves, bounties, challenges. Each level is announced, can run commands, and events can wait
 * for a level before they show up.
 */
public final class ServerProgress {
    public static class Points {
        public int goal = 50;
        public int boss = 20;
        public int arenaWave = 1;
        public int bounty = 5;
        public int challenge = 2;
    }

    public static class Level {
        public int points;
        public Map<String, String> name;
        /** Run by the console once, when the server reaches the level. */
        public List<String> commands = List.of();

        public Level() {
        }

        Level(int points, String english, String french) {
            this.points = points;
            this.name = Lang.texts(english, french);
        }
    }

    public static class Settings {
        public boolean enabled = true;
        public Points points = new Points();
        /** In order: the points needed in total for each level. */
        public List<Level> levels = List.of(
                new Level(25, "&aCamp", "&aCampement"),
                new Level(75, "&aHamlet", "&aHameau"),
                new Level(150, "&aVillage", "&aVillage"),
                new Level(300, "&eTown", "&eBourg"),
                new Level(500, "&eCity", "&eVille"),
                new Level(800, "&6Kingdom", "&6Royaume"),
                new Level(1200, "&6Empire", "&6Empire"),
                new Level(2000, "&dLegend", "&dLégende"));
    }

    private static Settings settings = new Settings();

    private ServerProgress() {
    }

    public static void reload() {
        settings = JsonConfig.load("progress.json", Settings.class, Settings::new);
    }

    public static Points points() {
        return settings.points;
    }

    public static int level(MinecraftServer server) {
        return Data.get(server).level;
    }

    public static void add(MinecraftServer server, int points) {
        if (!settings.enabled || points <= 0) {
            return;
        }
        Data data = Data.get(server);
        data.points += points;
        while (data.level < settings.levels.size() && data.points >= settings.levels.get(data.level).points) {
            Level reached = settings.levels.get(data.level);
            data.level++;
            int number = data.level;
            Announcements.post(server,
                    new Msg("sora.progress.level_up", "level", number, "name", Msg.localized(lang -> Texts.format(Lang.pick(reached.name, lang, "")))),
                    new Msg("sora.discord.progress_level_up", "level", number, "name", Msg.localized(lang -> Texts.format(Lang.pick(reached.name, lang, "")))));
            ConsoleCommands.run(server, reached.commands);
        }
        data.setDirty();
    }

    /** For /progress: the level, its name and what is left to the next one. */
    public static Msg status(MinecraftServer server) {
        Data data = Data.get(server);
        if (data.level >= settings.levels.size()) {
            return new Msg("sora.progress.max", "level", data.level, "points", data.points);
        }
        Level next = settings.levels.get(data.level);
        return new Msg("sora.progress.status", "level", data.level, "points", data.points, "next", next.points,
                "next_name", Msg.localized(lang -> Texts.format(Lang.pick(next.name, lang, ""))));
    }

    static final class Data extends SavedData {
        int points;
        int level;

        static Data get(MinecraftServer server) {
            return server.overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(Data::new, Data::load), "sora_progress");
        }

        private static Data load(CompoundTag tag, HolderLookup.Provider registries) {
            Data d = new Data();
            d.points = tag.getInt("points");
            d.level = tag.getInt("level");
            return d;
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            tag.putInt("points", points);
            tag.putInt("level", level);
            return tag;
        }
    }
}
