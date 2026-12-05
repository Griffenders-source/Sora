package com.griffenders.sora.event.types;

import com.griffenders.sora.event.SoraEvent;
import com.griffenders.sora.text.Msg;
import com.griffenders.sora.text.Texts;
import com.griffenders.sora.util.ConsoleCommands;
import com.griffenders.sora.util.Effects;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.BossEvent;

import java.util.List;

/**
 * No announcement at all: odd sounds, darkness and whispers for one player at a time.
 * Everyone online at the end gets a few levels, without a word.
 */
public class HauntedNight extends SoraEvent<HauntedNight.Settings> {
    private static final int EVERY_SECONDS = 15;
    private static final int WHISPERS = 4;

    public static class Settings extends SoraEvent.Settings {
        public double soundChance = 0.35;
        public double darknessChance = 0.20;
        public double whisperChance = 0.20;
        public List<String> sounds = List.of(
                "minecraft:ambient.cave",
                "minecraft:entity.enderman.stare",
                "minecraft:entity.ghast.scream",
                "minecraft:block.wooden_door.open",
                "minecraft:entity.warden.heartbeat");
        public int rewardXpLevels = 4;

        Settings() {
            minWorldDays = 3;
            durationMinutes = 9;
            weight = 6;
        }
    }

    public HauntedNight() {
        super("haunted_night", Settings.class, Settings::new);
    }

    @Override
    public BossEvent.BossBarColor color() {
        return BossEvent.BossBarColor.WHITE;
    }

    @Override
    public boolean nightOnly() {
        return true;
    }

    @Override
    public boolean silent() {
        return true;
    }

    @Override
    public void tick(MinecraftServer server) {
        List<ServerPlayer> players = server.getPlayerList().getPlayers();
        if (!every(EVERY_SECONDS) || players.isEmpty()) {
            return;
        }
        RandomSource random = server.overworld().getRandom();
        ServerPlayer player = players.get(random.nextInt(players.size()));
        double roll = random.nextDouble();
        if (roll < settings.soundChance) {
            if (!settings.sounds.isEmpty()) {
                playSound(player, settings.sounds.get(random.nextInt(settings.sounds.size())), random);
            }
        } else if (roll < settings.soundChance + settings.darknessChance) {
            Effects.apply(player, List.of(new Effects.Entry("minecraft:darkness", 0)), 80);
        } else if (roll < settings.soundChance + settings.darknessChance + settings.whisperChance) {
            player.sendSystemMessage(Texts.tr(player, "sora.event.haunted_night.whisper." + (1 + random.nextInt(WHISPERS))));
        }
    }

    // only this player hears it, a few blocks away, so it feels like something is there
    private static void playSound(ServerPlayer player, String id, RandomSource random) {
        ResourceLocation soundId = ResourceLocation.tryParse(id);
        if (soundId == null) {
            return;
        }
        BuiltInRegistries.SOUND_EVENT.getHolder(soundId).ifPresent(sound -> player.connection.send(new ClientboundSoundPacket(
                sound, SoundSource.AMBIENT,
                player.getX() + random.nextInt(13) - 6, player.getY(), player.getZ() + random.nextInt(13) - 6,
                0.8f, 1f, random.nextLong())));
    }

    @Override
    public Msg stop(MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            player.giveExperienceLevels(settings.rewardXpLevels);
            ConsoleCommands.run(server, settings.rewardCommands, player);
        }
        return Msg.NONE;
    }
}
