package com.griffenders.sora.event.types;

import com.griffenders.sora.Announcements;
import com.griffenders.sora.event.SoraEvent;
import com.griffenders.sora.event.WorldChanges;
import com.griffenders.sora.text.Msg;
import com.griffenders.sora.util.Places;
import com.griffenders.sora.util.Rewards;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;

/**
 * Either one big meteor, announced in advance, that leaves a rock with ores in its core, or a
 * shower of small ones around the players who are outside. By default the explosions hurt
 * but break nothing, and the rock goes away at the end.
 */
public class Meteors extends SoraEvent<Meteors.Settings> {
    private static final String FILE = "meteors.json";

    public static class Settings extends SoraEvent.Settings {
        /** big, small, or random to pick one of the two each time. */
        public String mode = "random";
        /** Off, explosions only hurt: nothing built can be damaged. */
        public boolean breakBlocks = false;
        public Big big = new Big();
        public Small small = new Small();

        Settings() {
            minWorldDays = 7;
            durationMinutes = 20;
        }
    }

    public static class Big {
        /** How far from a player it lands. */
        public int minDistance = 40;
        public int maxDistance = 120;
        /** Seconds between the announcement and the impact, to see it coming. */
        public int fallSeconds = 30;
        public float explosionPower = 6;
        /** Size of the rock it leaves. Only the part above ground is placed: nothing is dug. */
        public int rockRadius = 3;
        public List<String> rockBlocks = List.of("minecraft:blackstone", "minecraft:blackstone", "minecraft:magma_block", "minecraft:smooth_basalt");
        /** The blocks in the middle of the rock, the reason to go there. */
        public List<Ore> core = List.of(
                new Ore("minecraft:raw_iron_block", 4),
                new Ore("minecraft:raw_gold_block", 3),
                new Ore("minecraft:diamond_ore", 2),
                new Ore("minecraft:ancient_debris", 1));
        /** False leaves the rock in the world for good. */
        public boolean removeAfter = true;
    }

    public static class Small {
        public int everySeconds = 4;
        public int perPlayer = 2;
        /** They land up to this far from each player, never closer than 3 blocks. */
        public int radius = 20;
        public float explosionPower = 1.5f;
        public double fallSeconds = 1.5;
        /** At most one of these is left where a meteor lands. */
        public List<StarShower.Drop> drops = List.of(
                new StarShower.Drop("minecraft:raw_iron", 0.15),
                new StarShower.Drop("minecraft:raw_gold", 0.08),
                new StarShower.Drop("minecraft:diamond", 0.01));
    }

    public static class Ore {
        public String block;
        public int weight = 1;

        public Ore() {
        }

        Ore(String block, int weight) {
            this.block = block;
            this.weight = weight;
        }
    }

    private static final class Meteor {
        final Vec3 from;
        final Vec3 to;
        final int ticks;
        final boolean big;
        int age;

        Meteor(Vec3 from, Vec3 to, int ticks, boolean big) {
            this.from = from;
            this.to = to;
            this.ticks = Math.max(1, ticks);
            this.big = big;
        }
    }

    private final List<Meteor> falling = new ArrayList<>();
    private boolean big;
    private boolean landed;

    public Meteors() {
        super("meteors", Settings.class, Settings::new);
    }

    @Override
    public BossEvent.BossBarColor color() {
        return BossEvent.BossBarColor.RED;
    }

    @Override
    public Msg intro() {
        return new Msg("sora.event.meteors.intro_" + (big ? "big" : "small"));
    }

    @Override
    public Msg start(MinecraftServer server) throws CannotStart {
        ServerLevel level = server.overworld();
        RandomSource random = level.getRandom();
        big = switch (settings.mode.toLowerCase(Locale.ROOT)) {
            case "big" -> true;
            case "small" -> false;
            default -> random.nextBoolean();
        };
        falling.clear();
        landed = false;
        List<ServerPlayer> outside = level.players().stream().filter(p -> level.canSeeSky(p.blockPosition())).toList();
        if (!big) {
            return Msg.NONE;
        }
        List<ServerPlayer> players = outside.isEmpty() ? level.players() : outside;
        if (players.isEmpty()) {
            throw new CannotStart("nobody_in_overworld");
        }
        BlockPos near = players.get(random.nextInt(players.size())).blockPosition();
        double angle = random.nextDouble() * Math.PI * 2;
        int distance = settings.big.minDistance + random.nextInt(Math.max(1, settings.big.maxDistance - settings.big.minDistance + 1));
        BlockPos impact = Places.dryGroundNear(level, near.getX() + (int) (Math.cos(angle) * distance),
                        near.getZ() + (int) (Math.sin(angle) * distance), 16, 8, random)
                .orElseThrow(() -> new CannotStart("no_ground"));
        location = impact;
        keepLoaded(level, impact);
        Vec3 to = Vec3.atBottomCenterOf(impact);
        // comes in at a slant, from the side opposite the player, so it crosses their sky
        Vec3 from = to.add(Math.cos(angle) * 140, 180, Math.sin(angle) * 140);
        falling.add(new Meteor(from, to, settings.big.fallSeconds * 20, true));
        return new Msg("sora.event.at", "x", impact.getX(), "y", impact.getY(), "z", impact.getZ());
    }

    @Override
    public void tick(MinecraftServer server) {
        if (big || !every(Math.max(1, settings.small.everySeconds))) {
            return;
        }
        ServerLevel level = server.overworld();
        RandomSource random = level.getRandom();
        int radius = Math.max(4, settings.small.radius);
        for (ServerPlayer player : level.players()) {
            if (!level.canSeeSky(player.blockPosition())) {
                continue;
            }
            for (int i = 0; i < settings.small.perPlayer; i++) {
                double angle = random.nextDouble() * Math.PI * 2;
                double distance = 3 + random.nextDouble() * (radius - 3);
                int x = Mth.floor(player.getX() + Math.cos(angle) * distance);
                int z = Mth.floor(player.getZ() + Math.sin(angle) * distance);
                Vec3 to = new Vec3(x + 0.5, level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z), z + 0.5);
                Vec3 from = to.add(random.nextInt(41) - 20, 60, random.nextInt(41) - 20);
                falling.add(new Meteor(from, to, (int) (settings.small.fallSeconds * 20), false));
            }
        }
    }

    @Override
    public void gameTick(MinecraftServer server) {
        if (falling.isEmpty()) {
            return;
        }
        ServerLevel level = server.overworld();
        Iterator<Meteor> it = falling.iterator();
        while (it.hasNext()) {
            Meteor meteor = it.next();
            meteor.age++;
            Vec3 at = meteor.from.lerp(meteor.to, meteor.age / (double) meteor.ticks);
            if (meteor.big) {
                trail(level, ParticleTypes.FLAME, at, 25, 1.2);
                trail(level, ParticleTypes.LARGE_SMOKE, at, 10, 1.5);
                trail(level, ParticleTypes.LAVA, at, 3, 0.8);
            } else {
                trail(level, ParticleTypes.FLAME, at, 6, 0.2);
                trail(level, ParticleTypes.SMOKE, at, 4, 0.3);
            }
            if (meteor.age >= meteor.ticks) {
                it.remove();
                if (meteor.big) {
                    crash(server, level, meteor.to);
                } else {
                    land(level, meteor.to);
                }
            }
        }
    }

    // sent to each player with the long distance flag, or nobody would see it high in the sky
    private static void trail(ServerLevel level, ParticleOptions particle, Vec3 at, int count, double spread) {
        for (ServerPlayer player : level.players()) {
            level.sendParticles(player, particle, true, at.x, at.y, at.z, count, spread, spread, spread, 0.02);
        }
    }

    private Level.ExplosionInteraction interaction() {
        return settings.breakBlocks ? Level.ExplosionInteraction.TNT : Level.ExplosionInteraction.NONE;
    }

    private void crash(MinecraftServer server, ServerLevel level, Vec3 at) {
        level.explode(null, at.x, at.y, at.z, settings.big.explosionPower, false, interaction());
        BlockPos center = BlockPos.containing(at);
        List<BlockState> rock = WorldChanges.blocks(settings.big.rockBlocks, FILE);
        int radius = Mth.clamp(settings.big.rockRadius, 1, 6);
        RandomSource random = level.getRandom();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dy = -radius; dy <= radius; dy++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    double d = Math.sqrt(dx * dx + dy * dy + dz * dz);
                    // a slightly uneven edge looks less like a perfect ball
                    if (d > radius + 0.3 - random.nextFloat() * 0.6) {
                        continue;
                    }
                    BlockState state = d <= 1.0 ? coreBlock(random) : rock.isEmpty() ? null : WorldChanges.pick(rock, random);
                    if (state != null) {
                        WorldChanges.place(level, pos.set(center.getX() + dx, center.getY() + dy, center.getZ() + dz),
                                state, settings.big.removeAfter);
                    }
                }
            }
        }
        landed = true;
        Announcements.post(server,
                new Msg("sora.event.meteors.landed", "x", center.getX(), "y", center.getY(), "z", center.getZ()),
                new Msg("sora.discord.meteor_landed", "x", center.getX(), "y", center.getY(), "z", center.getZ()));
    }

    private BlockState coreBlock(RandomSource random) {
        List<Ore> ores = settings.big.core;
        int total = ores.stream().mapToInt(o -> Math.max(0, o.weight)).sum();
        if (total <= 0) {
            return null;
        }
        int roll = random.nextInt(total);
        for (Ore ore : ores) {
            roll -= Math.max(0, ore.weight);
            if (roll < 0) {
                List<BlockState> state = WorldChanges.blocks(List.of(ore.block), FILE);
                return state.isEmpty() ? null : state.get(0);
            }
        }
        return null;
    }

    private void land(ServerLevel level, Vec3 at) {
        level.explode(null, at.x, at.y, at.z, settings.small.explosionPower, false, interaction());
        double roll = level.getRandom().nextDouble();
        for (StarShower.Drop drop : settings.small.drops) {
            roll -= drop.chance;
            if (roll < 0) {
                Rewards.stack(new Rewards.Entry(drop.item, 1)).ifPresent(stack ->
                        level.addFreshEntity(new ItemEntity(level, at.x, at.y + 0.5, at.z, stack)));
                return;
            }
        }
    }

    @Override
    public Msg stop(MinecraftServer server) {
        falling.clear();
        if (!big) {
            return new Msg("sora.event.meteors.end_small");
        }
        if (!landed) {
            return new Msg("sora.event.meteors.missed");
        }
        return new Msg(settings.big.removeAfter ? "sora.event.meteors.end_big" : "sora.event.meteors.end_big_kept");
    }
}
