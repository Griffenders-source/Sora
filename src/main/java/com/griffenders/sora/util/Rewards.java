package com.griffenders.sora.util;

import com.griffenders.sora.Sora;
import com.griffenders.sora.text.Texts;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/** Weighted item pools from the JSON configs. Items from mods that aren't installed are skipped. */
public final class Rewards {
    private static final Set<String> warned = new HashSet<>();

    private Rewards() {
    }

    public static class Entry {
        public String item;
        public int count = 1;
        public int weight = 1;

        public Entry() {
        }

        public Entry(String item, int count) {
            this.item = item;
            this.count = count;
        }
    }

    /** A few rolls from each pool: e.g. 4 from the rare pool and 1 from the legendary one. */
    public static class Roll {
        public int rolls = 1;
        public List<Entry> pool = new ArrayList<>();

        public Roll() {
        }

        public Roll(int rolls, List<Entry> pool) {
            this.rolls = rolls;
            this.pool = new ArrayList<>(pool);
        }
    }

    public static List<ItemStack> roll(List<Roll> table, RandomSource random) {
        List<ItemStack> result = new ArrayList<>();
        for (Roll roll : table) {
            result.addAll(roll(roll.pool, roll.rolls, random));
        }
        return result;
    }

    // Vanilla only, so Sora works in any pack. Modpacks put their own items in the JSON files.
    public static List<Entry> good() {
        return List.of(new Entry("minecraft:diamond", 3), new Entry("minecraft:emerald", 12),
                new Entry("minecraft:experience_bottle", 16), new Entry("minecraft:golden_apple", 3),
                new Entry("minecraft:ender_pearl", 6), new Entry("minecraft:blaze_rod", 6),
                new Entry("minecraft:iron_ingot", 16), new Entry("minecraft:gold_ingot", 12));
    }

    public static List<Entry> rare() {
        return List.of(new Entry("minecraft:netherite_scrap", 2), new Entry("minecraft:totem_of_undying", 1),
                new Entry("minecraft:enchanted_golden_apple", 1), new Entry("minecraft:diamond", 8),
                new Entry("minecraft:shulker_shell", 2), new Entry("minecraft:echo_shard", 4),
                new Entry("minecraft:name_tag", 2), new Entry("minecraft:saddle", 1));
    }

    public static List<Entry> legendary() {
        return List.of(new Entry("minecraft:netherite_ingot", 1), new Entry("minecraft:nether_star", 1),
                new Entry("minecraft:elytra", 1), new Entry("minecraft:enchanted_golden_apple", 2),
                new Entry("minecraft:diamond_block", 2), new Entry("minecraft:heart_of_the_sea", 1));
    }

    public static Optional<ItemStack> stack(Entry entry) {
        ResourceLocation id = ResourceLocation.tryParse(entry.item);
        Optional<Item> item = id == null ? Optional.empty() : BuiltInRegistries.ITEM.getOptional(id);
        if (item.isEmpty()) {
            if (warned.add(entry.item)) {
                Sora.LOGGER.warn("Unknown item '{}' in a Sora reward list, it will be skipped", entry.item);
            }
            return Optional.empty();
        }
        return Optional.of(new ItemStack(item.get(), Math.max(1, entry.count)));
    }

    /** Picks {@code rolls} stacks, weighted, without caring about duplicates. */
    public static List<ItemStack> roll(List<Entry> pool, int rolls, RandomSource random) {
        List<Entry> valid = pool.stream().filter(e -> e.weight > 0 && stack(e).isPresent()).toList();
        int total = valid.stream().mapToInt(e -> e.weight).sum();
        List<ItemStack> result = new ArrayList<>();
        for (int i = 0; i < rolls && total > 0; i++) {
            int pick = random.nextInt(total);
            for (Entry entry : valid) {
                pick -= entry.weight;
                if (pick < 0) {
                    stack(entry).ifPresent(result::add);
                    break;
                }
            }
        }
        return result;
    }

    /** Gives the stacks, dropping what doesn't fit at the player's feet. */
    public static void give(ServerPlayer player, List<ItemStack> stacks) {
        for (ItemStack stack : stacks) {
            ItemStack copy = stack.copy();
            if (!player.getInventory().add(copy) && !copy.isEmpty()) {
                player.drop(copy, false);
            }
        }
    }

    /** Gives the loot and the levels, and tells the player what they got. */
    public static void grant(ServerPlayer player, List<ItemStack> loot, int levels) {
        give(player, loot);
        player.giveExperienceLevels(levels);
        Texts.send(player, "sora.reward", "items", describe(loot), "levels", levels);
    }

    /** The same, and the admin's commands for this reward. */
    public static void grant(ServerPlayer player, List<ItemStack> loot, int levels, List<String> commands) {
        grant(player, loot, levels);
        ConsoleCommands.run(player.server, commands, player);
    }

    /** Item names stay translatable, so each player's game shows them in their own language. */
    public static Component describe(List<ItemStack> stacks) {
        MutableComponent out = Component.empty();
        for (int i = 0; i < stacks.size(); i++) {
            if (i > 0) {
                out.append(", ");
            }
            out.append(stacks.get(i).getCount() + " × ").append(stacks.get(i).getHoverName());
        }
        return out;
    }
}
