package com.griffenders.sora.event.types;

import com.griffenders.sora.event.SoraEvent;
import com.griffenders.sora.player.Names;
import com.griffenders.sora.text.Msg;
import com.griffenders.sora.text.Texts;
import com.griffenders.sora.util.Effects;
import com.griffenders.sora.util.Rewards;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Monsters get stronger for a night; whoever kills enough of them is rewarded. */
public class BloodMoon extends SoraEvent<BloodMoon.Settings> {
    private static final int BUFF_EVERY_SECONDS = 15;

    public static class Settings extends SoraEvent.Settings {
        public int killsToWin = 10;
        public int radius = 48;
        public List<Effects.Entry> monsterEffects = List.of(
                new Effects.Entry("minecraft:strength", 0),
                new Effects.Entry("minecraft:speed", 0),
                new Effects.Entry("minecraft:resistance", 0));
        public int rewardRolls = 1;
        public int rewardXpLevels = 5;
        public List<Rewards.Entry> rewards = Rewards.rare();

        Settings() {
            minWorldDays = 5;
            durationMinutes = 9;
        }
    }

    private final Map<UUID, Integer> kills = new HashMap<>();

    public BloodMoon() {
        super("blood_moon", Settings.class, Settings::new);
    }

    @Override
    public BossEvent.BossBarColor color() {
        return BossEvent.BossBarColor.RED;
    }

    @Override
    public boolean nightOnly() {
        return true;
    }

    @Override
    public Msg start(MinecraftServer server) {
        kills.clear();
        return new Msg("sora.event.blood_moon.goal", "kills", settings.killsToWin);
    }

    @Override
    public void tick(MinecraftServer server) {
        if (!every(BUFF_EVERY_SECONDS)) {
            return;
        }
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            AABB area = player.getBoundingBox().inflate(settings.radius);
            for (Mob mob : player.serverLevel().getEntitiesOfClass(Mob.class, area, m -> m instanceof Enemy)) {
                Effects.apply(mob, settings.monsterEffects, (BUFF_EVERY_SECONDS + 5) * 20);
            }
        }
    }

    @Override
    public void onKill(ServerPlayer killer, LivingEntity victim) {
        if (!(victim instanceof Enemy)) {
            return;
        }
        int n = kills.merge(killer.getUUID(), 1, Integer::sum);
        killer.displayClientMessage(Texts.tr(killer, "sora.event.blood_moon.progress", "kills", n, "goal", settings.killsToWin), true);
    }

    @Override
    public Msg stop(MinecraftServer server) {
        List<String> winners = new ArrayList<>();
        for (Map.Entry<UUID, Integer> entry : kills.entrySet()) {
            ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
            if (player != null && entry.getValue() >= settings.killsToWin) {
                Rewards.grant(player, Rewards.roll(settings.rewards, settings.rewardRolls, player.getRandom()), settings.rewardXpLevels, settings.rewardCommands);
                winners.add(Names.of(player) + " (" + entry.getValue() + ")");
            }
        }
        return winners.isEmpty()
                ? new Msg("sora.event.blood_moon.nobody", "kills", settings.killsToWin)
                : new Msg("sora.event.blood_moon.winners", "players", String.join(", ", winners));
    }
}
