package com.griffenders.sora.event.types;

import com.griffenders.sora.event.SoraEvent;
import com.griffenders.sora.player.Names;
import com.griffenders.sora.text.Msg;
import com.griffenders.sora.text.Texts;
import com.griffenders.sora.util.Rewards;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.item.ItemStack;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class FishingContest extends SoraEvent<FishingContest.Settings> {
    public static class Settings extends SoraEvent.Settings {
        public int rewardRolls = 2;
        public int rewardXpLevels = 5;
        public List<Rewards.Entry> rewards = Rewards.rare();

        Settings() {
            minPlayers = 2;
            durationMinutes = 30;
        }
    }

    private final Map<UUID, Integer> catches = new HashMap<>();

    public FishingContest() {
        super("fishing_contest", Settings.class, Settings::new);
    }

    @Override
    public BossEvent.BossBarColor color() {
        return BossEvent.BossBarColor.BLUE;
    }

    @Override
    public Msg start(MinecraftServer server) {
        catches.clear();
        return Msg.NONE;
    }

    @Override
    public void onFish(ServerPlayer player, int caught) {
        int n = catches.merge(player.getUUID(), caught, Integer::sum);
        player.displayClientMessage(Texts.tr(player, "sora.event.fishing_contest.progress", "count", n), true);
    }

    @Override
    public Msg stop(MinecraftServer server) {
        ServerPlayer best = null;
        int bestCount = 0;
        for (Map.Entry<UUID, Integer> entry : catches.entrySet()) {
            ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
            if (player != null && entry.getValue() > bestCount) {
                best = player;
                bestCount = entry.getValue();
            }
        }
        if (best == null) {
            return new Msg("sora.event.fishing_contest.nobody");
        }
        List<ItemStack> loot = Rewards.roll(settings.rewards, settings.rewardRolls, best.getRandom());
        Rewards.grant(best, loot, settings.rewardXpLevels, settings.rewardCommands);
        return new Msg("sora.event.fishing_contest.winner",
                "player", Names.of(best),
                "count", bestCount,
                "items", Rewards.describe(loot));
    }
}
