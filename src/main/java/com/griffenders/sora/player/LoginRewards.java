package com.griffenders.sora.player;

import com.griffenders.sora.Sora;
import com.griffenders.sora.text.Texts;
import com.griffenders.sora.util.ConsoleCommands;
import com.griffenders.sora.util.JsonConfig;
import com.griffenders.sora.util.Rewards;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * A small gift on the first login of each day, a bit better for every day in a row, and a
 * starting kit on the very first visit.
 */
@EventBusSubscriber(modid = Sora.MOD_ID)
public final class LoginRewards {
    public static class Day {
        /** All of them are given. */
        public List<Rewards.Entry> items = List.of();
        /** And a few random ones on top. */
        public List<Rewards.Roll> random = List.of();
        public int xpLevels = 0;
        /** Run by the console, {player} being their name. */
        public List<String> commands = List.of();

        public Day() {
        }

        Day(int xpLevels, Rewards.Entry... items) {
            this.xpLevels = xpLevels;
            this.items = List.of(items);
        }
    }

    public static class Settings {
        public boolean dailyReward = true;
        /** Day 1, day 2... of a streak. */
        public List<Day> days = List.of(
                new Day(1, new Rewards.Entry("minecraft:bread", 8)),
                new Day(1, new Rewards.Entry("minecraft:iron_ingot", 4)),
                new Day(2, new Rewards.Entry("minecraft:experience_bottle", 8)),
                new Day(2, new Rewards.Entry("minecraft:golden_carrot", 8)),
                new Day(2, new Rewards.Entry("minecraft:emerald", 6)),
                new Day(3, new Rewards.Entry("minecraft:diamond", 1)),
                week());
        /** After the last day: true starts the list over, false gives the last day again and again. */
        public boolean loop = true;
        /** Days a player can miss without losing the streak. */
        public int graceDays = 0;

        public boolean firstJoinKit = true;
        public List<Rewards.Entry> kit = List.of(new Rewards.Entry("minecraft:bread", 16),
                new Rewards.Entry("minecraft:torch", 16), new Rewards.Entry("minecraft:oak_log", 8));
    }

    private static Day week() {
        Day day = new Day(5);
        day.random = List.of(new Rewards.Roll(1, Rewards.good()));
        return day;
    }

    private static Settings settings = new Settings();

    private LoginRewards() {
    }

    public static void reload() {
        settings = JsonConfig.load("login.json", Settings.class, Settings::new);
    }

    // after the welcome message
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        LoginData data = LoginData.get(player.server);
        if (settings.firstJoinKit && data.kitGiven.add(player.getUUID())) {
            data.setDirty();
            List<ItemStack> kit = settings.kit.stream().map(Rewards::stack).flatMap(Optional::stream).toList();
            if (!kit.isEmpty()) {
                Rewards.give(player, kit);
                Texts.send(player, "sora.login.kit", "items", Rewards.describe(kit));
            }
        }
        if (settings.dailyReward && !settings.days.isEmpty()) {
            daily(player, data);
        }
    }

    private static void daily(ServerPlayer player, LoginData data) {
        long today = LocalDate.now().toEpochDay();
        LoginData.Streak streak = data.streaks.get(player.getUUID());
        if (streak != null && streak.lastDay() >= today) {
            return;
        }
        boolean kept = streak != null && today - streak.lastDay() <= 1 + Math.max(0, settings.graceDays);
        int days = kept ? streak.days() + 1 : 1;
        data.streaks.put(player.getUUID(), new LoginData.Streak(today, days));
        data.setDirty();

        int count = settings.days.size();
        Day day = settings.days.get(settings.loop ? (days - 1) % count : Math.min(days, count) - 1);
        List<ItemStack> loot = new ArrayList<>();
        day.items.forEach(entry -> Rewards.stack(entry).ifPresent(loot::add));
        loot.addAll(Rewards.roll(day.random, player.getRandom()));
        Texts.send(player, "sora.login.daily", "days", days);
        if (!loot.isEmpty() || day.xpLevels > 0) {
            Rewards.grant(player, loot, day.xpLevels);
        }
        ConsoleCommands.run(player.server, day.commands, player);
    }
}
