package com.griffenders.sora.event.types;

import com.griffenders.sora.Sora;
import com.griffenders.sora.event.Events;
import com.griffenders.sora.util.Effects;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Enemy;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.PlayLevelSoundEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * The odd part of a custom event: mobs renamed (Dinnerbone flips them over), resized, made
 * lighter, lifted off the ground, their sounds swapped between species. Everything goes back
 * to normal when the event ends, including for mobs that were unloaded in between.
 */
@EventBusSubscriber(modid = Sora.MOD_ID)
public final class Twists {
    private static final String OLD_NAME = "sora_old_name";
    private static final String OLD_NAME_VISIBLE = "sora_old_name_visible";
    private static final int CHECK_EVERY_SECONDS = 2;

    public static class Settings {
        /** all, animals, monsters, or mob ids such as minecraft:sheep. */
        public List<String> mobs = List.of("all");
        /** Around each player. */
        public int radius = 48;
        /** A hidden name given to the mobs: Dinnerbone turns them upside down, jeb_ makes sheep rainbow. */
        public String mobName = "";
        /** A random value between min and max for each mob. */
        public List<Change> mobAttributes = List.of();
        public List<Change> playerAttributes = List.of();
        /** Given to the mobs every effects_every_seconds, for effects_seconds. */
        public List<Effects.Entry> mobEffects = List.of();
        public int effectsEverySeconds = 15;
        public int effectsSeconds = 3;
        /** Nobody, mob or player, gets hurt by falling. */
        public boolean noFallDamage = false;
        /** Each species makes the sounds of another one: sheep bark, cows hiss. */
        public boolean mixedUpSounds = false;

        boolean changesMobs() {
            return !mobName.isEmpty() || !mobAttributes.isEmpty() || !mobEffects.isEmpty();
        }
    }

    /** An attribute such as minecraft:generic.scale, multiplied (or raised, with add) by a value between min and max. */
    public static class Change {
        public String attribute;
        public double min = 1;
        public double max = 1;
        /** multiply or add */
        public String operation = "multiply";

        public Change() {
        }

        Change(String attribute, double min, double max) {
            this.attribute = attribute;
            this.min = min;
            this.max = max;
        }
    }

    private final Settings settings;
    private final Set<UUID> touched = new HashSet<>();
    private final Map<UUID, double[]> playerValues = new HashMap<>();
    private final Map<String, List<Holder.Reference<SoundEvent>>> soundsByKind = new HashMap<>();
    private final int seed;

    Twists(Settings settings, RandomSource random) {
        this.settings = settings;
        this.seed = random.nextInt();
    }

    @Nullable
    private static Twists running() {
        return Events.current() instanceof CustomEvent custom ? custom.twists() : null;
    }

    private static ResourceLocation modifierId(int index) {
        return ResourceLocation.fromNamespaceAndPath(Sora.MOD_ID, "event_twist_" + index);
    }

    void tick(MinecraftServer server, int elapsedSeconds) {
        List<ServerPlayer> players = server.getPlayerList().getPlayers();
        for (ServerPlayer player : players) {
            double[] values = playerValues.computeIfAbsent(player.getUUID(), u -> roll(settings.playerAttributes, player.getRandom()));
            apply(player, settings.playerAttributes, values);
        }
        if (!settings.changesMobs() || elapsedSeconds % CHECK_EVERY_SECONDS != 0) {
            return;
        }
        boolean pulse = !settings.mobEffects.isEmpty() && elapsedSeconds % Math.max(1, settings.effectsEverySeconds) == 0;
        Set<Mob> seen = new HashSet<>();
        for (ServerPlayer player : players) {
            seen.addAll(player.serverLevel().getEntitiesOfClass(Mob.class,
                    player.getBoundingBox().inflate(settings.radius), this::concerns));
        }
        for (Mob mob : seen) {
            if (touched.add(mob.getUUID())) {
                rename(mob);
                apply(mob, settings.mobAttributes, roll(settings.mobAttributes, mob.getRandom()));
            }
            if (pulse) {
                Effects.apply(mob, settings.mobEffects, Math.max(1, settings.effectsSeconds) * 20);
            }
        }
    }

    private boolean concerns(Mob mob) {
        for (String filter : settings.mobs) {
            boolean match = switch (filter) {
                case "all" -> true;
                case "animals" -> mob instanceof Animal;
                case "monsters" -> mob instanceof Enemy;
                default -> filter.equals(BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()).toString());
            };
            if (match) {
                return true;
            }
        }
        return false;
    }

    private static double[] roll(List<Change> changes, RandomSource random) {
        double[] values = new double[changes.size()];
        for (int i = 0; i < values.length; i++) {
            Change c = changes.get(i);
            values[i] = c.min + random.nextDouble() * Math.max(0, c.max - c.min);
        }
        return values;
    }

    private static void apply(LivingEntity entity, List<Change> changes, double[] values) {
        for (int i = 0; i < changes.size() && i < values.length; i++) {
            Change change = changes.get(i);
            Optional<AttributeInstance> instance = attribute(change.attribute).map(entity::getAttribute);
            if (instance.isEmpty() || instance.get().hasModifier(modifierId(i))) {
                continue;
            }
            boolean add = "add".equals(change.operation);
            // transient: never saved, so a crash or an unloaded chunk can't make it last
            instance.get().addTransientModifier(new AttributeModifier(modifierId(i),
                    add ? values[i] : values[i] - 1,
                    add ? AttributeModifier.Operation.ADD_VALUE : AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
    }

    private static void undo(LivingEntity entity, List<Change> changes) {
        for (int i = 0; i < changes.size(); i++) {
            int index = i;
            attribute(changes.get(i).attribute).map(entity::getAttribute)
                    .ifPresent(instance -> instance.removeModifier(modifierId(index)));
        }
    }

    private static Optional<Holder<Attribute>> attribute(String id) {
        ResourceLocation location = ResourceLocation.tryParse(id == null ? "" : id);
        return location == null ? Optional.empty() : BuiltInRegistries.ATTRIBUTE.getHolder(location).map(h -> h);
    }

    private void rename(Mob mob) {
        if (settings.mobName.isEmpty()) {
            return;
        }
        CompoundTag data = mob.getPersistentData();
        if (!data.contains(OLD_NAME)) {
            Component old = mob.getCustomName();
            data.putString(OLD_NAME, old == null ? "" : Component.Serializer.toJson(old, mob.registryAccess()));
            data.putBoolean(OLD_NAME_VISIBLE, mob.isCustomNameVisible());
        }
        mob.setCustomName(Component.literal(settings.mobName));
        mob.setCustomNameVisible(false);
    }

    private static void restoreName(Entity entity) {
        CompoundTag data = entity.getPersistentData();
        if (!data.contains(OLD_NAME)) {
            return;
        }
        String old = data.getString(OLD_NAME);
        entity.setCustomName(old.isEmpty() ? null : Component.Serializer.fromJson(old, entity.registryAccess()));
        entity.setCustomNameVisible(data.getBoolean(OLD_NAME_VISIBLE));
        data.remove(OLD_NAME);
        data.remove(OLD_NAME_VISIBLE);
    }

    void stop(MinecraftServer server) {
        for (UUID uuid : touched) {
            for (ServerLevel level : server.getAllLevels()) {
                Entity entity = level.getEntity(uuid);
                if (entity instanceof LivingEntity living) {
                    restoreName(living);
                    undo(living, settings.mobAttributes);
                }
            }
        }
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            undo(player, settings.playerAttributes);
        }
        touched.clear();
        playerValues.clear();
    }

    /** The sound another species makes in the same situation (ambient, hurt, death...). */
    private Holder<SoundEvent> swap(Holder<SoundEvent> sound) {
        ResourceLocation id = sound.value().getLocation();
        String[] parts = id.getPath().split("\\.");
        if (parts.length != 3 || !parts[0].equals("entity")) {
            return sound;
        }
        List<Holder.Reference<SoundEvent>> pool = soundsByKind.computeIfAbsent(parts[2], kind -> {
            List<Holder.Reference<SoundEvent>> found = new ArrayList<>();
            BuiltInRegistries.SOUND_EVENT.holders().forEach(h -> {
                String[] p = h.key().location().getPath().split("\\.");
                if (p.length == 3 && p[0].equals("entity") && p[2].equals(kind)) {
                    found.add(h);
                }
            });
            return found;
        });
        if (pool.size() < 2) {
            return sound;
        }
        return pool.get(Mth.abs((parts[1].hashCode() * 31 + seed) % pool.size()));
    }

    @SubscribeEvent
    static void onSound(PlayLevelSoundEvent.AtPosition event) {
        Twists twists = running();
        if (twists == null || !twists.settings.mixedUpSounds || event.getLevel().isClientSide() || event.getSound() == null) {
            return;
        }
        if (event.getSource() == SoundSource.NEUTRAL || event.getSource() == SoundSource.HOSTILE) {
            event.setSound(twists.swap(event.getSound()));
        }
    }

    @SubscribeEvent
    static void onFall(LivingFallEvent event) {
        Twists twists = running();
        if (twists != null && twists.settings.noFallDamage) {
            event.setDamageMultiplier(0);
        }
    }

    // a mob renamed by an event and unloaded before it ended gets its name back when it comes back
    @SubscribeEvent
    static void onJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() || !event.getEntity().getPersistentData().contains(OLD_NAME)) {
            return;
        }
        Twists twists = running();
        if (twists == null || !twists.touched.contains(event.getEntity().getUUID())) {
            restoreName(event.getEntity());
        }
    }
}
