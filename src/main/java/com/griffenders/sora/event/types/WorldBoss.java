package com.griffenders.sora.event.types;

import com.griffenders.sora.Sora;
import com.griffenders.sora.event.Events;
import com.griffenders.sora.event.SoraEvent;
import com.griffenders.sora.player.Names;
import com.griffenders.sora.progress.ServerProgress;
import com.griffenders.sora.text.Lang;
import com.griffenders.sora.text.Msg;
import com.griffenders.sora.text.Texts;
import com.griffenders.sora.util.Effects;
import com.griffenders.sora.util.Places;
import com.griffenders.sora.util.Rewards;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * A boss to beat together: a mob made bigger and tougher, with several lives, a health bar,
 * and a reward for everyone who hit it. Meant to be a good moment, not a punishment: the
 * defaults are small and its health grows with the number of players.
 */
@EventBusSubscriber(modid = Sora.MOD_ID)
public class WorldBoss extends SoraEvent<WorldBoss.Settings> {
    private static final ResourceLocation MODIFIER = ResourceLocation.fromNamespaceAndPath(Sora.MOD_ID, "world_boss");

    public static class Settings extends SoraEvent.Settings {
        /** One is picked at random, by weight. Any mob works, modded ones and the Ender Dragon included. */
        public List<Boss> bosses = List.of(
                new Boss("minecraft:zombie", "&2Rotten Giant", "&2Géant pourri", 3, 40, 2.2)
                        .with(new Effects.Entry("minecraft:regeneration", 0), new Effects.Entry("minecraft:fire_resistance", 0)),
                new Boss("minecraft:skeleton", "&fBone Archer", "&fArcher d'os", 2, 50, 1.6)
                        .with(new Effects.Entry("minecraft:fire_resistance", 0)),
                new Boss("minecraft:spider", "&8Spider Queen", "&8Reine araignée", 2, 45, 2.5)
                        .minions("minecraft:cave_spider", 4),
                new Boss("minecraft:witch", "&5Old Witch", "&5Vieille sorcière", 3, 30, 1.5)
                        .with(new Effects.Entry("minecraft:regeneration", 0)));
        public int minDistance = 30;
        public int maxDistance = 60;
        /** Extra health for each player online after the first: 0.5 = +50 % each. */
        public double healthPerPlayer = 0.5;
        /** Everyone who did at least this share of the damage gets the reward. */
        public double minDamageShare = 0.05;
        public List<Rewards.Roll> loot = List.of(new Rewards.Roll(2, Rewards.rare()));
        public int rewardXpLevels = 5;

        Settings() {
            durationMinutes = 20;
            minWorldDays = 15;
            weight = 6;
        }
    }

    public static class Boss {
        public String mob;
        public Map<String, String> name;
        public int weight = 1;
        /** The health bar refills this many times before it really dies. */
        public int lives = 2;
        /** Health of one life, for a single player online. */
        public double health = 40;
        public double damage = 1.5;
        public double scale = 1.5;
        public double speed = 1.0;
        public List<Effects.Entry> effects = List.of();
        public Map<String, String> equipment = Map.of();
        /** Smaller mobs that come along. */
        public String minion = "";
        public int minions = 0;

        public Boss() {
        }

        Boss(String mob, String english, String french, int lives, double health, double scale) {
            this.mob = mob;
            this.name = Lang.texts(english, french);
            this.lives = lives;
            this.health = health;
            this.scale = scale;
        }

        Boss with(Effects.Entry... effects) {
            this.effects = List.of(effects);
            return this;
        }

        Boss minions(String mob, int count) {
            this.minion = mob;
            this.minions = count;
            return this;
        }

        String name(String lang) {
            return Lang.pick(name, lang, mob);
        }
    }

    @Nullable
    private Boss boss;
    @Nullable
    private UUID bossId;
    private final List<UUID> minionIds = new ArrayList<>();
    private int livesLeft;
    private final Map<UUID, Float> damageDealt = new HashMap<>();
    @Nullable
    private ServerBossEvent healthBar;
    private boolean defeated;

    public WorldBoss() {
        super("world_boss", Settings.class, Settings::new);
    }

    @Override
    public BossEvent.BossBarColor color() {
        return BossEvent.BossBarColor.RED;
    }

    @Override
    public Msg start(MinecraftServer server) throws CannotStart {
        ServerLevel level = server.overworld();
        RandomSource random = level.getRandom();
        boss = pick(random);
        if (boss == null) {
            throw new CannotStart("no_boss");
        }
        List<ServerPlayer> players = level.players().stream().filter(p -> level.canSeeSky(p.blockPosition())).toList();
        if (players.isEmpty()) {
            players = level.players();
        }
        if (players.isEmpty()) {
            throw new CannotStart("nobody_in_overworld");
        }
        BlockPos near = players.get(random.nextInt(players.size())).blockPosition();
        double angle = random.nextDouble() * Math.PI * 2;
        int distance = settings.minDistance + random.nextInt(Math.max(1, settings.maxDistance - settings.minDistance + 1));
        BlockPos pos = Places.dryGroundNear(level, near.getX() + (int) (Math.cos(angle) * distance),
                near.getZ() + (int) (Math.sin(angle) * distance), 12, 8, random).orElseThrow(() -> new CannotStart("no_ground"));

        Mob mob = spawn(level, boss.mob, pos, random);
        if (mob == null) {
            throw new CannotStart("boss_failed");
        }
        double health = boss.health * (1 + settings.healthPerPlayer * Math.max(0, server.getPlayerCount() - 1));
        attribute(mob, Attributes.MAX_HEALTH).ifPresent(a -> a.setBaseValue(health));
        mob.setHealth((float) health);
        modify(mob, Attributes.ATTACK_DAMAGE, boss.damage);
        modify(mob, Attributes.SCALE, boss.scale);
        modify(mob, Attributes.MOVEMENT_SPEED, boss.speed);
        boss.equipment.forEach((slot, item) -> {
            try {
                EquipmentSlot equipmentSlot = EquipmentSlot.byName(slot);
                Rewards.stack(new Rewards.Entry(item, 1)).ifPresent(stack -> {
                    mob.setItemSlot(equipmentSlot, stack);
                    mob.setDropChance(equipmentSlot, 0);
                });
            } catch (IllegalArgumentException e) {
                Sora.LOGGER.warn("world_boss.json: unknown equipment slot '{}'", slot);
            }
        });
        Effects.apply(mob, boss.effects, -1);
        mob.setCustomName(Texts.format(boss.name(Lang.server())));
        mob.setCustomNameVisible(true);
        bossId = mob.getUUID();
        livesLeft = Math.max(1, boss.lives);
        damageDealt.clear();
        defeated = false;
        minionIds.clear();
        for (int i = 0; i < boss.minions; i++) {
            Mob minion = spawn(level, boss.minion, pos, random);
            if (minion != null) {
                minionIds.add(minion.getUUID());
            }
        }
        location = pos;
        keepLoaded(level, pos);
        healthBar = new ServerBossEvent(mob.getDisplayName(), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_10);
        server.getPlayerList().getPlayers().forEach(healthBar::addPlayer);
        updateBar(mob);
        return new Msg("sora.event.world_boss.appeared", "boss", Msg.localized(boss::name),
                "x", pos.getX(), "y", pos.getY(), "z", pos.getZ());
    }

    @Nullable
    private Boss pick(RandomSource random) {
        List<Boss> usable = settings.bosses.stream()
                .filter(b -> b.mob != null)
                .filter(b -> Optional.ofNullable(ResourceLocation.tryParse(b.mob)).filter(BuiltInRegistries.ENTITY_TYPE::containsKey).isPresent())
                .toList();
        int total = usable.stream().mapToInt(b -> Math.max(0, b.weight)).sum();
        if (total <= 0) {
            return null;
        }
        int roll = random.nextInt(total);
        for (Boss b : usable) {
            roll -= Math.max(0, b.weight);
            if (roll < 0) {
                return b;
            }
        }
        return null;
    }

    @Nullable
    private static Mob spawn(ServerLevel level, String id, BlockPos pos, RandomSource random) {
        ResourceLocation location = ResourceLocation.tryParse(id);
        if (location == null || !(BuiltInRegistries.ENTITY_TYPE.get(location).create(level) instanceof Mob mob)) {
            return null;
        }
        mob.moveTo(pos.getX() + random.nextInt(5) - 2 + 0.5, pos.getY(), pos.getZ() + random.nextInt(5) - 2 + 0.5, random.nextFloat() * 360, 0);
        EventHooks.finalizeMobSpawn(mob, level, level.getCurrentDifficultyAt(pos), MobSpawnType.EVENT, null);
        mob.setPersistenceRequired();
        Events.own(mob);
        level.addFreshEntity(mob);
        return mob;
    }

    private static Optional<AttributeInstance> attribute(LivingEntity entity, Holder<Attribute> attribute) {
        return Optional.ofNullable(entity.getAttribute(attribute));
    }

    private static void modify(LivingEntity entity, Holder<Attribute> attribute, double multiplier) {
        if (multiplier != 1) {
            attribute(entity, attribute).ifPresent(a -> a.addOrUpdateTransientModifier(
                    new AttributeModifier(MODIFIER, multiplier - 1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL)));
        }
    }

    @Nullable
    private LivingEntity bossEntity(MinecraftServer server) {
        if (bossId == null) {
            return null;
        }
        for (ServerLevel level : server.getAllLevels()) {
            if (level.getEntity(bossId) instanceof LivingEntity living) {
                return living;
            }
        }
        return null;
    }

    private void updateBar(LivingEntity entity) {
        if (healthBar != null) {
            healthBar.setProgress(Math.max(0, Math.min(1, entity.getHealth() / entity.getMaxHealth())));
            healthBar.setName(Component.empty().append(entity.getDisplayName())
                    .append(Texts.tr(Lang.server(), "sora.event.world_boss.lives", "lives", livesLeft)));
        }
    }

    @Override
    public void gameTick(MinecraftServer server) {
        if (healthBar == null || server.getTickCount() % 5 != 0) {
            return;
        }
        LivingEntity entity = bossEntity(server);
        if (entity != null) {
            updateBar(entity);
        }
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (!healthBar.getPlayers().contains(player)) {
                healthBar.addPlayer(player);
            }
        }
    }

    @SubscribeEvent
    static void onDamage(LivingDamageEvent.Post event) {
        if (Events.current() instanceof WorldBoss world && event.getEntity().getUUID().equals(world.bossId)
                && event.getSource().getEntity() instanceof ServerPlayer player) {
            world.damageDealt.merge(player.getUUID(), event.getNewDamage(), Float::sum);
        }
    }

    // before anything else hears of the death, so a life can be taken instead
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void onDeath(LivingDeathEvent event) {
        if (!(Events.current() instanceof WorldBoss world) || !event.getEntity().getUUID().equals(world.bossId)) {
            return;
        }
        LivingEntity entity = event.getEntity();
        if (world.livesLeft > 1) {
            event.setCanceled(true);
            world.livesLeft--;
            entity.setHealth(entity.getMaxHealth());
            if (entity.level() instanceof ServerLevel level) {
                level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, entity.getX(), entity.getY() + 1, entity.getZ(), 60, 0.6, 1, 0.6, 0.4);
                level.playSound(null, entity.blockPosition(), SoundEvents.TOTEM_USE, SoundSource.HOSTILE, 1.5f, 0.8f);
            }
            world.updateBar(entity);
            return;
        }
        world.defeated = true;
        ServerProgress.add(entity.getServer(), ServerProgress.points().boss);
        Events.endSoon();
    }

    @Override
    public Msg stop(MinecraftServer server) {
        if (healthBar != null) {
            healthBar.removeAllPlayers();
            healthBar = null;
        }
        LivingEntity entity = bossEntity(server);
        if (entity != null && entity.isAlive()) {
            entity.discard();
        }
        for (UUID uuid : minionIds) {
            for (ServerLevel level : server.getAllLevels()) {
                Entity minion = level.getEntity(uuid);
                if (minion != null) {
                    minion.discard();
                }
            }
        }
        minionIds.clear();
        bossId = null;
        if (!defeated || boss == null) {
            return boss == null ? Msg.NONE : new Msg("sora.event.world_boss.left", "boss", Msg.localized(boss::name));
        }
        float total = (float) damageDealt.values().stream().mapToDouble(Float::doubleValue).sum();
        List<String> heroes = new ArrayList<>();
        for (Map.Entry<UUID, Float> entry : damageDealt.entrySet()) {
            ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
            if (player == null || total <= 0 || entry.getValue() / total < settings.minDamageShare) {
                continue;
            }
            List<ItemStack> loot = Rewards.roll(settings.loot, player.getRandom());
            Rewards.grant(player, loot, settings.rewardXpLevels, settings.rewardCommands);
            heroes.add(Names.of(player));
        }
        return new Msg("sora.event.world_boss.defeated", "boss", Msg.localized(boss::name), "players", String.join(", ", heroes));
    }
}
