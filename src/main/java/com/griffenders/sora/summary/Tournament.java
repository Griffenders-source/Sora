package com.griffenders.sora.summary;

import com.griffenders.sora.player.Mailbox;
import com.griffenders.sora.text.Texts;
import com.griffenders.sora.util.JsonConfig;
import com.griffenders.sora.util.Rewards;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * The best players of the week, by the same score as the weekly summary, get a prize when the
 * summary goes out. Those offline get it at their next login.
 */
public final class Tournament {
    public static class Prize {
        public List<Rewards.Entry> items = List.of();
        public List<Rewards.Roll> random = List.of();
        public int xpLevels = 0;
        /** Run by the console when the winner is online, {player} being their name. */
        public List<String> commands = List.of();

        public Prize() {
        }

        Prize(int xpLevels, int rolls, List<Rewards.Entry> pool) {
            this.xpLevels = xpLevels;
            this.random = List.of(new Rewards.Roll(rolls, pool));
        }
    }

    public static class Settings {
        public boolean enabled = true;
        /** Fewer minutes of play in the week and a player can't win. */
        public int minPlaytimeMinutes = 60;
        /** First place, second place... */
        public List<Prize> prizes = List.of(
                new Prize(10, 2, Rewards.rare()),
                new Prize(6, 2, Rewards.good()),
                new Prize(3, 1, Rewards.good()));
    }

    record Entry(UUID player, String name, long playtime, double score) {
    }

    private static Settings settings = new Settings();

    private Tournament() {
    }

    public static void reload() {
        settings = JsonConfig.load("tournament.json", Settings.class, Settings::new);
    }

    static void award(MinecraftServer server, List<Entry> entries) {
        if (!settings.enabled || settings.prizes.isEmpty()) {
            return;
        }
        long minPlaytime = settings.minPlaytimeMinutes * 60_000L;
        List<Entry> ranked = new ArrayList<>(entries.stream().filter(e -> e.playtime() >= minPlaytime && e.score() > 0).toList());
        ranked.sort((a, b) -> Double.compare(b.score(), a.score()));
        for (int i = 0; i < ranked.size() && i < settings.prizes.size(); i++) {
            Entry winner = ranked.get(i);
            Prize prize = settings.prizes.get(i);
            List<ItemStack> loot = new ArrayList<>();
            prize.items.forEach(entry -> Rewards.stack(entry).ifPresent(loot::add));
            loot.addAll(Rewards.roll(prize.random, server.overworld().getRandom()));
            int place = i + 1;
            Texts.broadcast(server, lang -> Texts.tr(lang, "sora.tournament.winner", "place", place, "player", winner.name()));
            Mailbox.send(server, winner.player(), loot, prize.xpLevels, prize.commands);
        }
    }
}
