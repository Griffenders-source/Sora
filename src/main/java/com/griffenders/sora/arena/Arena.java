package com.griffenders.sora.arena;

import com.griffenders.sora.Sora;
import com.griffenders.sora.player.Names;
import com.griffenders.sora.progress.ServerProgress;
import com.griffenders.sora.text.Texts;
import com.griffenders.sora.util.ConsoleCommands;
import com.griffenders.sora.util.Effects;
import com.griffenders.sora.util.JsonConfig;
import com.griffenders.sora.util.Rewards;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Waves of mobs in a place set by an admin, for the players who join. Nobody dies in the arena:
 * a player who would have died is sent back where they came from, with everything they carry.
 */
@EventBusSubscriber(modid = Sora.MOD_ID)
public final class Arena {
    private static final String TAG = "sora_arena";
    private static final int[] COUNTDOWN_CALLS = {20, 10, 5, 3, 2, 1};

    public static class Group {
        public String mob;
        public int count = 1;
        /** Given for the whole wave, e.g. speed or resistance. */
        public List<Effects.Entry> effects = List.of();

        public Group() {
        }

        Group(String mob, int count) {
            this.mob = mob;
            this.count = count;
        }
    }

    public static class Wave {
        public List<Group> mobs = List.of();

        public Wave() {
        }

        Wave(Group... mobs) {
            this.mobs = List.of(mobs);
        }
    }

    public static class Settings {
        public boolean enabled = true;
        public int radius = 16;
        public int countdownSeconds = 30;
        public int breakSeconds = 10;
        /** A wave nobody manages to finish (a mob stuck in a wall) ends after this. */
        public int maxWaveSeconds = 180;
        /** More mobs for each player after the first, as a share of the wave: 0.5 is half again. */
        public double extraPerPlayer = 0.5;
        /** Fire resistance for every mob, or zombies and skeletons burn in the sun before the fight. */
        public boolean fireResistant = true;
        public List<Wave> waves = List.of(
                new Wave(new Group("minecraft:zombie", 4)),
                new Wave(new Group("minecraft:zombie", 4), new Group("minecraft:skeleton", 2)),
                new Wave(new Group("minecraft:spider", 3), new Group("minecraft:zombie", 3)),
                new Wave(new Group("minecraft:husk", 3), new Group("minecraft:skeleton", 3)),
                new Wave(new Group("minecraft:vindicator", 1), new Group("minecraft:zombie", 5)),
                new Wave(new Group("minecraft:witch", 1), new Group("minecraft:stray", 3), new Group("minecraft:husk", 4)));
        /** After the last wave, it comes back bigger each time. Off: the game is won after the last wave. */
        public boolean endless = true;
        /** How much bigger each extra wave gets: 0.25 is a quarter more. */
        public double endlessGrowth = 0.25;
        public int xpLevelsPerWave = 1;
        /** Every few waves, a bonus on top of the levels. 0: never. */
        public int bonusEveryWaves = 5;
        public List<Rewards.Roll> bonus = List.of(new Rewards.Roll(1, Rewards.good()));
        /** Run for each player after each wave, {player} being their name and {wave} the wave. */
        public List<String> waveCommands = List.of();
    }

    private enum Phase { IDLE, COUNTDOWN, FIGHT, BREAK }

    private record Return(ResourceKey<Level> dimension, Vec3 pos, float yRot, float xRot) {
    }

    private static Settings settings = new Settings();
    private static Phase phase = Phase.IDLE;
    private static final Map<UUID, Return> players = new LinkedHashMap<>();
    private static final Set<UUID> mobs = new HashSet<>();
    private static int wave;
    private static int timer;

    private Arena() {
    }

    public static void reload() {
        settings = JsonConfig.load("arena.json", Settings.class, Settings::new);
    }

    public static boolean enabled() {
        return settings.enabled;
    }

    public static boolean isSet(MinecraftServer server) {
        return ArenaData.get(server).dimension != null;
    }

    public static void place(ServerPlayer player) {
        ArenaData data = ArenaData.get(player.server);
        data.dimension = player.level().dimension();
        data.center = player.position();
        data.setDirty();
    }

    public static int radius() {
        return settings.radius;
    }

    public static void remove(MinecraftServer server) {
        end(server);
        ArenaData data = ArenaData.get(server);
        data.dimension = null;
        data.setDirty();
    }

    /** The text key of the answer to /arena join. */
    public static String join(ServerPlayer player) {
        if (phase == Phase.FIGHT || phase == Phase.BREAK) {
            return players.containsKey(player.getUUID()) ? "sora.arena.already" : "sora.arena.running";
        }
        if (players.containsKey(player.getUUID())) {
            return "sora.arena.already";
        }
        players.put(player.getUUID(), null);
        if (phase == Phase.IDLE) {
            phase = Phase.COUNTDOWN;
            timer = Math.max(5, settings.countdownSeconds);
            String name = Names.of(player);
            Texts.broadcast(player.server, lang -> Texts.tr(lang, "sora.arena.countdown", "player", name, "seconds", timer));
        }
        return "sora.arena.joined";
    }

    public static boolean leave(ServerPlayer player) {
        if (!players.containsKey(player.getUUID())) {
            return false;
        }
        eliminate(player, true);
        return true;
    }

    public static void status(CommandSourceStack source) {
        ArenaData data = ArenaData.get(source.getServer());
        String key = switch (phase) {
            case IDLE -> "sora.arena.idle";
            case COUNTDOWN -> "sora.arena.waiting";
            default -> "sora.arena.status";
        };
        Texts.reply(source, key, "wave", wave, "players", players.size(), "seconds", timer, "record", data.record);
    }

    public static void stop(MinecraftServer server) {
        end(server);
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (phase == Phase.IDLE || server.getTickCount() % 20 != 0) {
            return;
        }
        ArenaData data = ArenaData.get(server);
        ServerLevel level = data.dimension == null ? null : server.getLevel(data.dimension);
        if (level == null || players.isEmpty()) {
            end(server);
            return;
        }
        switch (phase) {
            case COUNTDOWN -> {
                timer--;
                if (timer <= 0) {
                    bringIn(server, level, data.center);
                    startWave(level, data.center, 1);
                } else if (contains(COUNTDOWN_CALLS, timer)) {
                    tell(server, "sora.arena.starts_in", "seconds", timer);
                }
            }
            case FIGHT -> fight(server, level, data.center);
            case BREAK -> {
                checkPlayers(server, level, data.center);
                if (--timer <= 0 && phase == Phase.BREAK) {
                    startWave(level, data.center, wave + 1);
                }
            }
            default -> {
            }
        }
    }

    private static boolean contains(int[] values, int value) {
        for (int v : values) {
            if (v == value) {
                return true;
            }
        }
        return false;
    }

    private static void bringIn(MinecraftServer server, ServerLevel level, Vec3 center) {
        for (UUID uuid : new ArrayList<>(players.keySet())) {
            ServerPlayer player = server.getPlayerList().getPlayer(uuid);
            if (player == null) {
                players.remove(uuid);
                continue;
            }
            players.put(uuid, new Return(player.level().dimension(), player.position(), player.getYRot(), player.getXRot()));
            player.teleportTo(level, center.x, center.y, center.z, player.getYRot(), player.getXRot());
        }
    }

    private static void startWave(ServerLevel level, Vec3 center, int number) {
        if (players.isEmpty() || settings.waves.isEmpty()) {
            return;
        }
        wave = number;
        phase = Phase.FIGHT;
        timer = 0;
        double size = (1 + Math.max(0, settings.extraPerPlayer) * (players.size() - 1)) * growth(number);
        Wave plan = settings.waves.get(Math.min(number, settings.waves.size()) - 1);
        RandomSource random = level.getRandom();
        for (Group group : plan.mobs) {
            Optional<ResourceLocation> id = Optional.ofNullable(ResourceLocation.tryParse(group.mob == null ? "" : group.mob));
            var type = id.flatMap(BuiltInRegistries.ENTITY_TYPE::getOptional);
            if (type.isEmpty()) {
                Sora.LOGGER.warn("arena.json: unknown mob '{}'", group.mob);
                continue;
            }
            int count = Math.max(1, (int) Math.round(group.count * size));
            for (int i = 0; i < count; i++) {
                if (!(type.get().create(level) instanceof Mob mob)) {
                    break;
                }
                BlockPos pos = spawnPos(level, center, random);
                mob.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, random.nextFloat() * 360, 0);
                EventHooks.finalizeMobSpawn(mob, level, level.getCurrentDifficultyAt(pos), MobSpawnType.EVENT, null);
                mob.setPersistenceRequired();
                mob.addTag(TAG);
                Effects.apply(mob, group.effects, MobEffectInstance.INFINITE_DURATION);
                if (settings.fireResistant) {
                    mob.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, MobEffectInstance.INFINITE_DURATION, 0, false, false));
                }
                mobs.add(mob.getUUID());
                level.addFreshEntity(mob);
            }
        }
        tell(level.getServer(), "sora.arena.wave", "wave", number, "count", mobs.size());
    }

    private static double growth(int number) {
        int extra = number - settings.waves.size();
        return extra > 0 ? 1 + Math.max(0, settings.endlessGrowth) * extra : 1;
    }

    /** On the edge of the arena, at about the height of its centre. */
    private static BlockPos spawnPos(ServerLevel level, Vec3 center, RandomSource random) {
        double distance = settings.radius * 0.75;
        for (int attempt = 0; attempt < 12; attempt++) {
            double angle = random.nextDouble() * Math.PI * 2;
            BlockPos column = BlockPos.containing(center.x + Math.cos(angle) * distance, center.y, center.z + Math.sin(angle) * distance);
            for (int dy = 4; dy >= -6; dy--) {
                BlockPos pos = column.above(dy);
                if (standable(level, pos)) {
                    return pos;
                }
            }
        }
        return BlockPos.containing(center);
    }

    private static boolean standable(ServerLevel level, BlockPos pos) {
        return level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP)
                && level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()
                && level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty()
                && level.getFluidState(pos).isEmpty();
    }

    private static void fight(MinecraftServer server, ServerLevel level, Vec3 center) {
        checkPlayers(server, level, center);
        if (phase != Phase.FIGHT) {
            return;
        }
        timer++;
        List<ServerPlayer> fighters = players.keySet().stream()
                .map(server.getPlayerList()::getPlayer)
                .filter(p -> p != null)
                .toList();
        mobs.removeIf(uuid -> {
            Entity entity = level.getEntity(uuid);
            if (!(entity instanceof Mob mob) || !mob.isAlive()) {
                return true;
            }
            // a mob that wandered off comes back, one with nothing to do goes for a player
            if (mob.position().distanceTo(center) > settings.radius * 1.5) {
                BlockPos pos = spawnPos(level, center, level.getRandom());
                mob.teleportTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
            }
            if (mob.getTarget() == null || !mob.getTarget().isAlive()) {
                fighters.stream().min(Comparator.comparingDouble(p -> p.distanceToSqr(mob))).ifPresent(mob::setTarget);
            }
            return false;
        });
        if (mobs.isEmpty() || timer > settings.maxWaveSeconds) {
            cleared(server, level);
        }
    }

    private static void checkPlayers(MinecraftServer server, ServerLevel level, Vec3 center) {
        for (UUID uuid : new ArrayList<>(players.keySet())) {
            ServerPlayer player = server.getPlayerList().getPlayer(uuid);
            if (player == null) {
                players.remove(uuid);
            } else if (player.level() != level || player.position().distanceTo(center) > settings.radius * 1.5) {
                eliminate(player, false);
            }
        }
        if (players.isEmpty()) {
            end(server);
        }
    }

    private static void cleared(MinecraftServer server, ServerLevel level) {
        discardMobs(server);
        boolean bonus = settings.bonusEveryWaves > 0 && wave % settings.bonusEveryWaves == 0;
        for (UUID uuid : players.keySet()) {
            ServerPlayer player = server.getPlayerList().getPlayer(uuid);
            if (player != null) {
                Texts.send(player, "sora.arena.cleared", "wave", wave);
                List<ItemStack> loot = bonus ? Rewards.roll(settings.bonus, player.getRandom()) : List.of();
                if (!loot.isEmpty() || settings.xpLevelsPerWave > 0) {
                    Rewards.grant(player, loot, settings.xpLevelsPerWave);
                }
                int cleared = wave;
                ConsoleCommands.run(server, settings.waveCommands.stream().map(c -> c.replace("{wave}", String.valueOf(cleared))).toList(), player);
            }
        }
        record(server, wave);
        ServerProgress.add(server, ServerProgress.points().arenaWave);
        if (!settings.endless && wave >= settings.waves.size()) {
            tell(server, "sora.arena.won");
            end(server);
            return;
        }
        phase = Phase.BREAK;
        timer = Math.max(3, settings.breakSeconds);
        tell(server, "sora.arena.next", "seconds", timer);
    }

    private static void record(MinecraftServer server, int reached) {
        ArenaData data = ArenaData.get(server);
        if (reached <= data.record) {
            return;
        }
        data.record = reached;
        data.recordPlayers = players.keySet().stream()
                .map(server.getPlayerList()::getPlayer)
                .filter(p -> p != null)
                .map(Names::of)
                .collect(Collectors.joining(", "));
        data.setDirty();
    }

    private static void eliminate(ServerPlayer player, boolean sendBack) {
        Return back = players.remove(player.getUUID());
        if (back != null) {
            if (sendBack) {
                ServerLevel level = player.server.getLevel(back.dimension());
                if (level != null) {
                    player.teleportTo(level, back.pos().x, back.pos().y, back.pos().z, back.yRot(), back.xRot());
                }
            }
            Texts.send(player, "sora.arena.out", "wave", Math.max(0, wave - (phase == Phase.FIGHT ? 1 : 0)));
        } else {
            Texts.send(player, "sora.arena.left");
        }
    }

    private static void end(MinecraftServer server) {
        if (phase == Phase.IDLE) {
            return;
        }
        boolean played = phase != Phase.COUNTDOWN;
        for (UUID uuid : new ArrayList<>(players.keySet())) {
            ServerPlayer player = server.getPlayerList().getPlayer(uuid);
            if (player != null) {
                eliminate(player, true);
            }
        }
        players.clear();
        discardMobs(server);
        phase = Phase.IDLE;
        if (played) {
            ArenaData data = ArenaData.get(server);
            int reached = wave;
            Texts.broadcast(server, lang -> Texts.tr(lang, "sora.arena.end", "wave", reached, "record", data.record,
                    "players", data.recordPlayers));
        }
        wave = 0;
    }

    private static void discardMobs(MinecraftServer server) {
        for (UUID uuid : mobs) {
            for (ServerLevel level : server.getAllLevels()) {
                Entity entity = level.getEntity(uuid);
                if (entity != null) {
                    entity.discard();
                }
            }
        }
        mobs.clear();
    }

    private static void tell(MinecraftServer server, String key, Object... args) {
        for (UUID uuid : players.keySet()) {
            ServerPlayer player = server.getPlayerList().getPlayer(uuid);
            if (player != null) {
                Texts.send(player, key, args);
            }
        }
    }

    // nobody dies in the arena: they are sent back instead, keeping their things
    @SubscribeEvent(priority = EventPriority.HIGH)
    static void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && players.containsKey(player.getUUID())
                && (phase == Phase.FIGHT || phase == Phase.BREAK)) {
            event.setCanceled(true);
            player.setHealth(player.getMaxHealth());
            player.clearFire();
            player.removeAllEffects();
            eliminate(player, true);
        }
    }

    @SubscribeEvent
    static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && players.containsKey(player.getUUID())) {
            eliminate(player, true);
        }
    }

    // mobs left over from a game that was running when the server stopped
    @SubscribeEvent
    static void onJoin(EntityJoinLevelEvent event) {
        Entity entity = event.getEntity();
        if (!event.getLevel().isClientSide() && entity.getTags().contains(TAG) && !mobs.contains(entity.getUUID())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    static void onServerStopping(ServerStoppingEvent event) {
        end(event.getServer());
    }
}
