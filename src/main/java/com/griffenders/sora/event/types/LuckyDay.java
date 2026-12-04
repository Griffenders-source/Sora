package com.griffenders.sora.event.types;

import com.griffenders.sora.event.SoraEvent;
import com.griffenders.sora.text.Msg;
import com.griffenders.sora.util.Effects;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;

import java.util.List;

public class LuckyDay extends SoraEvent<LuckyDay.Settings> {
    private static final int REFRESH_SECONDS = 15;

    public static class Settings extends SoraEvent.Settings {
        public List<Effects.Entry> effects = List.of(
                new Effects.Entry("minecraft:luck", 1),
                new Effects.Entry("minecraft:hero_of_the_village", 0));

        Settings() {
            durationMinutes = 120;
        }
    }

    public LuckyDay() {
        super("lucky_day", Settings.class, Settings::new);
    }

    @Override
    public BossEvent.BossBarColor color() {
        return BossEvent.BossBarColor.GREEN;
    }

    @Override
    public void tick(MinecraftServer server) {
        if (every(REFRESH_SECONDS)) {
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                Effects.apply(player, settings.effects, (REFRESH_SECONDS + 25) * 20);
            }
        }
    }

    @Override
    public Msg stop(MinecraftServer server) {
        return new Msg("sora.event.lucky_day.end");
    }
}
