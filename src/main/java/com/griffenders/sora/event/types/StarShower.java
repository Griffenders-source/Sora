package com.griffenders.sora.event.types;

import com.griffenders.sora.event.SoraEvent;
import com.griffenders.sora.text.Msg;
import com.griffenders.sora.util.Rewards;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;

import java.util.List;

/** At night, experience and a few shiny things fall from the sky around players who are outside. */
public class StarShower extends SoraEvent<StarShower.Settings> {
    private static final int EVERY_SECONDS = 15;

    public static class Drop {
        public String item;
        public double chance;

        public Drop() {
        }

        Drop(String item, double chance) {
            this.item = item;
            this.chance = chance;
        }
    }

    public static class Settings extends SoraEvent.Settings {
        public int orbsPerPlayer = 3;
        public int orbMinXp = 8;
        public int orbMaxXp = 20;
        public List<Drop> drops = List.of(
                new Drop("minecraft:diamond", 0.04),
                new Drop("minecraft:amethyst_shard", 0.21),
                new Drop("minecraft:glowstone_dust", 0.20));

        Settings() {
            durationMinutes = 8;
        }
    }

    public StarShower() {
        super("star_shower", Settings.class, Settings::new);
    }

    @Override
    public BossEvent.BossBarColor color() {
        return BossEvent.BossBarColor.PURPLE;
    }

    @Override
    public boolean nightOnly() {
        return true;
    }

    @Override
    public void tick(MinecraftServer server) {
        if (!every(EVERY_SECONDS)) {
            return;
        }
        ServerLevel level = server.overworld();
        RandomSource random = level.getRandom();
        for (ServerPlayer player : level.players()) {
            if (!level.canSeeSky(player.blockPosition())) {
                continue;
            }
            double x = player.getX();
            double y = player.getY();
            double z = player.getZ();
            for (int i = 0; i < settings.orbsPerPlayer; i++) {
                int xp = settings.orbMinXp + random.nextInt(Math.max(1, settings.orbMaxXp - settings.orbMinXp + 1));
                level.addFreshEntity(new ExperienceOrb(level, x + random.nextInt(9) - 4, y + 8, z + random.nextInt(9) - 4, xp));
            }
            level.sendParticles(ParticleTypes.END_ROD, x, y + 12, z, 60, 6, 2, 6, 0.02);

            double roll = random.nextDouble();
            for (Drop drop : settings.drops) {
                roll -= drop.chance;
                if (roll < 0) {
                    Rewards.stack(new Rewards.Entry(drop.item, 1)).ifPresent(stack ->
                            level.addFreshEntity(new ItemEntity(level, x + random.nextInt(7) - 3, y + 10, z + random.nextInt(7) - 3, stack)));
                    break;
                }
            }
        }
    }

    @Override
    public Msg stop(MinecraftServer server) {
        return new Msg("sora.event.star_shower.end");
    }
}
