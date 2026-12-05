package com.griffenders.sora.event.types;

import com.griffenders.sora.Sora;
import com.griffenders.sora.event.Events;
import com.griffenders.sora.event.SoraEvent;
import com.griffenders.sora.particle.ParticleEffects;
import com.griffenders.sora.text.Lang;
import com.griffenders.sora.text.Msg;
import com.griffenders.sora.util.Effects;
import com.griffenders.sora.util.JsonConfig;
import com.griffenders.sora.util.Mods;
import com.griffenders.sora.util.Places;
import com.griffenders.sora.util.Rewards;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.item.ItemEntity;
import net.neoforged.neoforge.event.EventHooks;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

/**
 * An event written entirely in a JSON file of config/sora/events/custom/: waves of mobs,
 * effects on players, things falling from the sky, particles. Sora ships a few that only
 * appear when the mod they are about is installed.
 */
public class CustomEvent extends SoraEvent<CustomEvent.Settings> {
    private static final String FOLDER = "events/custom/";

    public static class Settings extends SoraEvent.Settings {
        public Map<String, String> name = Map.of();
        public Map<String, String> intro = Map.of();
        public Map<String, String> end = Map.of();
        /** pink, blue, red, green, yellow, purple or white */
        public String color = "purple";
        /** Starts only at dusk and ends at dawn. */
        public boolean nightOnly = false;
        /** Mobs, drops and particles only reach players under the open sky. */
        public boolean outsideOnly = true;
        /** Given to every player while the event runs. */
        public List<Effects.Entry> playerEffects = List.of();
        public List<Wave> waves = List.of();
        public int dropEverySeconds = 10;
        /** At most one of these falls near each player every drop_every_seconds. */
        public List<StarShower.Drop> drops = List.of();
        public List<ParticleEffects.Layer> particles = List.of();
        /** The odd part: renamed, resized or floating mobs, swapped sounds, other gravity... */
        public Twists.Settings twists = new Twists.Settings();
    }

    /** Mobs that keep coming around the players. */
    public static class Wave {
        public List<String> mobs = List.of();
        public int everySeconds = 60;
        public int perPlayer = 1;
        public int minDistance = 10;
        public int maxDistance = 24;
        /** Above the ground, for flying mobs. */
        public int height = 0;
        /** No more of this wave alive at the same time. */
        public int maxAlive = 10;
        public List<Effects.Entry> effects = List.of();
        public Map<String, String> equipment = Map.of();
        /** False lets them stay in the world once the event is over. */
        public boolean removeAfter = true;

        public Wave() {
        }

        Wave(int everySeconds, int perPlayer, int maxAlive, String... mobs) {
            this.everySeconds = everySeconds;
            this.perPlayer = perPlayer;
            this.maxAlive = maxAlive;
            this.mobs = List.of(mobs);
        }
    }

    private final Map<Wave, List<UUID>> spawned = new HashMap<>();
    @Nullable
    private Twists twists;

    public CustomEvent(String id, Settings defaults) {
        super(id, Settings.class, () -> defaults);
    }

    /** The custom events found in the folder, after writing the shipped ones whose mods are here. */
    public static List<CustomEvent> load() {
        Path folder = Sora.configDir().resolve(FOLDER);
        ShippedEvents.all().forEach((id, settings) -> {
            if (Mods.missing(settings.requiredMods).isEmpty() && !Files.exists(folder.resolve(id + ".json"))) {
                JsonConfig.load(FOLDER + id + ".json", Settings.class, () -> settings);
            }
        });
        if (!Files.isDirectory(folder)) {
            return List.of();
        }
        try (Stream<Path> files = Files.list(folder)) {
            return files.map(f -> f.getFileName().toString())
                    .filter(name -> name.endsWith(".json"))
                    .map(name -> name.substring(0, name.length() - ".json".length()))
                    .sorted()
                    .map(id -> new CustomEvent(id, ShippedEvents.all().getOrDefault(id, new Settings())))
                    .toList();
        } catch (IOException e) {
            Sora.LOGGER.warn("Could not list {}", folder, e);
            return List.of();
        }
    }

    @Override
    protected String file() {
        return FOLDER + id() + ".json";
    }

    private Msg text(Map<String, String> texts) {
        return new Msg("sora.event.custom_text", "text", Msg.localized(lang -> Lang.pick(texts, lang, "")));
    }

    @Override
    public Msg name() {
        return new Msg("sora.event.custom_text", "text", Msg.localized(lang -> Lang.pick(settings.name, lang, id())));
    }

    @Override
    public Msg intro() {
        return text(settings.intro);
    }

    @Override
    public BossEvent.BossBarColor color() {
        try {
            return BossEvent.BossBarColor.valueOf(settings.color.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return BossEvent.BossBarColor.PURPLE;
        }
    }

    @Override
    public boolean nightOnly() {
        return settings.nightOnly;
    }

    @Override
    public Msg start(MinecraftServer server) {
        spawned.clear();
        twists = new Twists(settings.twists, server.overworld().getRandom());
        return Msg.NONE;
    }

    @Nullable
    Twists twists() {
        return twists;
    }

    private List<ServerPlayer> concerned(MinecraftServer server) {
        return server.getPlayerList().getPlayers().stream()
                .filter(p -> !p.isSpectator())
                .filter(p -> !settings.outsideOnly || p.serverLevel().canSeeSky(p.blockPosition()))
                .toList();
    }

    @Override
    public void tick(MinecraftServer server) {
        if (every(15) && !settings.playerEffects.isEmpty()) {
            server.getPlayerList().getPlayers().forEach(p -> Effects.apply(p, settings.playerEffects, 40 * 20));
        }
        if (twists != null) {
            twists.tick(server, elapsedSeconds());
        }
        List<ServerPlayer> players = concerned(server);
        for (Wave wave : settings.waves) {
            if (every(Math.max(1, wave.everySeconds))) {
                players.forEach(p -> spawnWave(p, wave));
            }
        }
        if (!settings.drops.isEmpty() && every(Math.max(1, settings.dropEverySeconds))) {
            players.forEach(this::drop);
        }
    }

    @Override
    public void gameTick(MinecraftServer server) {
        if (settings.particles.isEmpty()) {
            return;
        }
        for (ServerPlayer player : concerned(server)) {
            settings.particles.forEach(layer -> ParticleEffects.show(player, layer));
        }
    }

    private void spawnWave(ServerPlayer player, Wave wave) {
        ServerLevel level = player.serverLevel();
        List<UUID> alive = spawned.computeIfAbsent(wave, w -> new ArrayList<>());
        alive.removeIf(uuid -> {
            Entity e = level.getEntity(uuid);
            return e == null || !e.isAlive();
        });
        List<EntityType<?>> types = wave.mobs.stream()
                .map(ResourceLocation::tryParse)
                .filter(Objects::nonNull)
                .flatMap(id -> BuiltInRegistries.ENTITY_TYPE.getOptional(id).stream())
                .toList();
        if (types.isEmpty()) {
            return;
        }
        RandomSource random = level.getRandom();
        for (int i = 0; i < wave.perPlayer && alive.size() < wave.maxAlive; i++) {
            Optional<BlockPos> ground = groundAround(level, player, wave, random);
            if (ground.isEmpty() || !(types.get(random.nextInt(types.size())).create(level) instanceof Mob mob)) {
                continue;
            }
            BlockPos pos = ground.get().above(wave.height);
            mob.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, random.nextFloat() * 360, 0);
            EventHooks.finalizeMobSpawn(mob, level, level.getCurrentDifficultyAt(pos), MobSpawnType.EVENT, null);
            mob.setPersistenceRequired();
            wave.equipment.forEach((slot, item) -> {
                try {
                    EquipmentSlot equipmentSlot = EquipmentSlot.byName(slot);
                    Rewards.stack(new Rewards.Entry(item, 1)).ifPresent(stack -> {
                        mob.setItemSlot(equipmentSlot, stack);
                        mob.setDropChance(equipmentSlot, 0);
                    });
                } catch (IllegalArgumentException e) {
                    Sora.LOGGER.warn("{}: unknown equipment slot '{}'", file(), slot);
                }
            });
            Effects.apply(mob, wave.effects, MobEffectInstance.INFINITE_DURATION);
            if (wave.removeAfter) {
                Events.own(mob);
            }
            level.addFreshEntity(mob);
            alive.add(mob.getUUID());
        }
    }

    private static Optional<BlockPos> groundAround(ServerLevel level, ServerPlayer player, Wave wave, RandomSource random) {
        int min = Math.max(2, wave.minDistance);
        int max = Math.max(min + 1, wave.maxDistance);
        for (int tries = 0; tries < 4; tries++) {
            double angle = random.nextDouble() * Math.PI * 2;
            double distance = min + random.nextDouble() * (max - min);
            Optional<BlockPos> ground = Places.dryGround(level,
                    (int) Math.floor(player.getX() + Math.cos(angle) * distance),
                    (int) Math.floor(player.getZ() + Math.sin(angle) * distance));
            if (ground.isPresent()) {
                return ground;
            }
        }
        return Optional.empty();
    }

    private void drop(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        RandomSource random = level.getRandom();
        double roll = random.nextDouble();
        for (StarShower.Drop drop : settings.drops) {
            roll -= drop.chance;
            if (roll < 0) {
                Rewards.stack(new Rewards.Entry(drop.item, 1)).ifPresent(stack -> level.addFreshEntity(new ItemEntity(level,
                        player.getX() + random.nextInt(9) - 4, player.getY() + 10, player.getZ() + random.nextInt(9) - 4, stack)));
                return;
            }
        }
    }

    @Override
    public Msg stop(MinecraftServer server) {
        for (Map.Entry<Wave, List<UUID>> entry : spawned.entrySet()) {
            if (!entry.getKey().removeAfter) {
                continue;
            }
            for (UUID uuid : entry.getValue()) {
                for (ServerLevel level : server.getAllLevels()) {
                    Entity mob = level.getEntity(uuid);
                    if (mob != null) {
                        mob.discard();
                    }
                }
            }
        }
        spawned.clear();
        if (twists != null) {
            twists.stop(server);
            twists = null;
        }
        return settings.end.isEmpty() ? Msg.NONE : text(settings.end);
    }
}
