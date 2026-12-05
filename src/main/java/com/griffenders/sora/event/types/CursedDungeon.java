package com.griffenders.sora.event.types;

import com.griffenders.sora.Sora;
import com.griffenders.sora.event.Events;
import com.griffenders.sora.event.EventsData;
import com.griffenders.sora.event.SoraEvent;
import com.griffenders.sora.player.Names;
import com.griffenders.sora.text.Lang;
import com.griffenders.sora.text.Msg;
import com.griffenders.sora.util.Places;
import com.griffenders.sora.util.Rewards;
import com.mojang.datafixers.util.Pair;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.structure.Structure;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * A chest guarded by tougher monsters appears next to a structure, at the top of a ruined
 * tower unless that is turned off. The first player to take something from it ends the event.
 */
public class CursedDungeon extends SoraEvent<CursedDungeon.Settings> {
    public static class Settings extends SoraEvent.Settings {
        /** Surface structures work best. Unknown ids are skipped, so modded ones are fine. */
        public List<String> structures = List.of(
                "minecraft:ruined_portal", "minecraft:pillager_outpost", "minecraft:desert_pyramid",
                "minecraft:jungle_pyramid", "minecraft:swamp_hut", "minecraft:igloo", "minecraft:trail_ruins");
        public int minDistance = 150;
        public int maxDistance = 1500;
        /** Each search can take a moment on big modded worlds, so only a few are tried. */
        public int structuresTried = 3;
        public int guardians = 4;
        public List<String> guardianTypes = List.of("minecraft:zombie", "minecraft:skeleton", "minecraft:husk", "minecraft:stray");
        public Map<String, String> guardianEquipment = Map.of(
                "mainhand", "minecraft:iron_sword",
                "chest", "minecraft:iron_chestplate",
                "head", "minecraft:iron_helmet");
        public List<Rewards.Roll> loot = List.of(
                new Rewards.Roll(4, Rewards.rare()),
                new Rewards.Roll(1, Rewards.legendary()));
        public Tower tower = new Tower();

        Settings() {
            minWorldDays = 10;
            durationMinutes = 120;
        }
    }

    public static class Tower {
        /** Off: only the chest, on the ground. */
        public boolean enabled = true;
        /** Half the width: 3 makes a 7 by 7 tower. */
        public int radius = 3;
        public int height = 9;
        /** Picked at random for each block, so a few cracked and mossy ones make it look old. */
        public List<String> wallBlocks = List.of(
                "minecraft:stone_bricks", "minecraft:stone_bricks", "minecraft:mossy_stone_bricks",
                "minecraft:cracked_stone_bricks", "minecraft:cobblestone");
        public List<String> floorBlocks = List.of("minecraft:cobblestone", "minecraft:mossy_cobblestone");
        public int roofGuardians = 2;
        public List<String> roofGuardianTypes = List.of("minecraft:skeleton", "minecraft:stray");
        /** False leaves the tower standing for good once the event is over. */
        public boolean removeAfter = true;
    }

    private final List<UUID> guards = new ArrayList<>();
    private boolean towerComesDown;
    private int stacks;
    private boolean looted;
    private String looter;

    public CursedDungeon() {
        super("cursed_dungeon", Settings.class, Settings::new);
    }

    @Override
    public BossEvent.BossBarColor color() {
        return BossEvent.BossBarColor.PINK;
    }

    @Override
    public Msg start(MinecraftServer server) throws CannotStart {
        ServerLevel level = server.overworld();
        RandomSource random = level.getRandom();
        List<ServerPlayer> players = level.players();
        if (players.isEmpty()) {
            throw new CannotStart("nobody_in_overworld");
        }
        BlockPos from = players.get(random.nextInt(players.size())).blockPosition();
        BlockPos structure = findStructure(level, from).orElseThrow(() -> new CannotStart("no_structure"));
        List<ItemStack> items = Rewards.roll(settings.loot, random);
        if (items.isEmpty()) {
            throw new CannotStart("chest_failed");
        }
        DungeonTower tower = settings.tower.enabled
                ? DungeonTower.build(level, structure.getX(), structure.getZ(), settings.tower, random).orElse(null)
                : null;
        if (settings.tower.enabled && tower == null) {
            Sora.LOGGER.info("No room for the cursed tower near {}, the chest stays on the ground", structure.toShortString());
        }
        BlockPos pos = tower != null
                ? tower.inside
                : Places.dryGroundNear(level, structure.getX() + 3, structure.getZ() + 3, 12, 8, random)
                        .orElseThrow(() -> new CannotStart("no_ground"));
        Component name = Component.literal(Lang.get(Lang.server(), "sora.event.cursed_dungeon.chest"));
        if (!Places.placeChest(level, pos, name, items)) {
            throw new CannotStart("chest_failed");
        }
        towerComesDown = tower != null && settings.tower.removeAfter;
        EventsData data = EventsData.get(server);
        data.eventChest = pos;
        data.setDirty();
        keepLoaded(level, pos);
        stacks = items.size();
        looted = false;
        looter = null;
        location = pos;
        guards.clear();
        if (tower != null) {
            int spread = tower.radius - 1;
            spawnGuardians(level, settings.guardianTypes, settings.guardians, tower.inside, spread, random);
            spawnGuardians(level, settings.tower.roofGuardianTypes, settings.tower.roofGuardians, tower.roof, spread, random);
        } else {
            spawnGuardians(level, settings.guardianTypes, settings.guardians, pos.above(), 4, random);
        }
        return new Msg("sora.event.at", "x", pos.getX(), "y", pos.getY(), "z", pos.getZ());
    }

    private Optional<BlockPos> findStructure(ServerLevel level, BlockPos from) {
        Registry<Structure> registry = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        List<Holder<Structure>> candidates = new ArrayList<>();
        for (String name : settings.structures) {
            ResourceLocation id = ResourceLocation.tryParse(name);
            if (id != null) {
                registry.getHolder(ResourceKey.create(Registries.STRUCTURE, id)).ifPresent(candidates::add);
            }
        }
        Collections.shuffle(candidates);
        int radiusChunks = Math.max(1, settings.maxDistance / 16);
        for (Holder<Structure> holder : candidates.subList(0, Math.min(settings.structuresTried, candidates.size()))) {
            long t0 = System.currentTimeMillis();
            Pair<BlockPos, Holder<Structure>> found = level.getChunkSource().getGenerator()
                    .findNearestMapStructure(level, HolderSet.direct(holder), from, radiusChunks, false);
            Sora.LOGGER.debug("Looked for {} in {} ms", holder.getRegisteredName(), System.currentTimeMillis() - t0);
            if (found == null) {
                continue;
            }
            double distance = Math.sqrt(found.getFirst().distSqr(new BlockPos(from.getX(), found.getFirst().getY(), from.getZ())));
            if (distance >= settings.minDistance && distance <= settings.maxDistance) {
                return Optional.of(found.getFirst());
            }
        }
        return Optional.empty();
    }

    private void spawnGuardians(ServerLevel level, List<String> typeIds, int count, BlockPos center, int spread, RandomSource random) {
        List<EntityType<?>> types = typeIds.stream()
                .map(ResourceLocation::tryParse)
                .filter(Objects::nonNull)
                .flatMap(id -> BuiltInRegistries.ENTITY_TYPE.getOptional(id).stream())
                .toList();
        if (types.isEmpty()) {
            return;
        }
        Component name = Component.literal(Lang.get(Lang.server(), "sora.event.cursed_dungeon.guardian"));
        for (int i = 0; i < count; i++) {
            Entity entity = types.get(random.nextInt(types.size())).create(level);
            if (!(entity instanceof Mob mob)) {
                continue;
            }
            mob.moveTo(center.getX() + random.nextInt(spread * 2 + 1) - spread + 0.5, center.getY(),
                    center.getZ() + random.nextInt(spread * 2 + 1) - spread + 0.5, random.nextFloat() * 360, 0);
            mob.setPersistenceRequired();
            mob.setCustomName(name);
            settings.guardianEquipment.forEach((slot, item) -> {
                try {
                    EquipmentSlot equipmentSlot = EquipmentSlot.byName(slot);
                    Rewards.stack(new Rewards.Entry(item, 1)).ifPresent(stack -> {
                        mob.setItemSlot(equipmentSlot, stack);
                        mob.setDropChance(equipmentSlot, 0);
                    });
                } catch (IllegalArgumentException e) {
                    Sora.LOGGER.warn("cursed_dungeon.json: unknown equipment slot '{}'", slot);
                }
            });
            mob.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, MobEffectInstance.INFINITE_DURATION, 0, true, false));
            mob.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, MobEffectInstance.INFINITE_DURATION, 0, true, false));
            Events.own(mob);
            level.addFreshEntity(mob);
            guards.add(mob.getUUID());
        }
    }

    @Override
    public void tick(MinecraftServer server) {
        if (location == null || looted) {
            return;
        }
        ServerLevel level = server.overworld();
        int left = Places.stacksIn(level, location);
        if (left < stacks) {
            looted = true;
            looter = Places.nearestPlayer(level, location, 16).map(p -> Names.of(p)).orElse(null);
            Events.endSoon();
        }
    }

    @Override
    public Msg stop(MinecraftServer server) {
        ServerLevel level = server.overworld();
        for (UUID uuid : guards) {
            Entity guard = level.getEntity(uuid);
            if (guard != null) {
                guard.discard();
            }
        }
        guards.clear();
        if (location != null && towerComesDown && looted) {
            // the floor under it is about to go, what the looter left falls to the ground
            Places.spillChest(level, location);
        } else if (location != null && !looted) {
            Places.removeChest(level, location);
        }
        EventsData data = EventsData.get(server);
        data.eventChest = null;
        data.setDirty();
        if (looted) {
            return looter != null
                    ? new Msg("sora.event.cursed_dungeon.looted_by", "player", looter)
                    : new Msg("sora.event.cursed_dungeon.looted");
        }
        return new Msg("sora.event.cursed_dungeon.nobody");
    }
}
