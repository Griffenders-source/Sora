package com.griffenders.sora.particle;

import com.griffenders.sora.Sora;
import com.griffenders.sora.command.Permissions;
import com.griffenders.sora.config.SoraConfig;
import com.griffenders.sora.text.Lang;
import com.griffenders.sora.title.Titles;
import com.griffenders.sora.util.JsonConfig;
import com.griffenders.sora.util.Mods;
import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.arguments.ParticleArgument;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Particles players can wear: around them, behind them as they walk, in a ring or a spiral.
 * Every effect is a list of layers in particles.json, so new ones need no code.
 */
@EventBusSubscriber(modid = Sora.MOD_ID)
public final class ParticleEffects {
    // squared distance a player must move in one tick to leave a trail
    private static final double MOVING = 0.0004;

    public static class Layer {
        /** Same syntax as the /particle command, e.g. dust{color:[1.0,0.2,0.2],scale:1.0} */
        public String particle = "minecraft:flame";
        /** aura, trail (only while moving), ring or helix. */
        public String shape = "aura";
        public int everyTicks = 2;
        public int count = 1;
        /** Above the feet. */
        public double height = 1.0;
        /** Random offset of each particle, sideways and upwards. */
        public double spread = 0;
        public double spreadY = 0;
        public double speed = 0;
        /** For ring and helix. */
        public double radius = 0.6;
        public int points = 8;
        /** Degrees turned each tick. */
        public double spin = 6;
        /** For helix: how high it climbs and how many times it goes around. */
        public double rise = 2.0;
        public double turns = 1.5;

        public Layer() {
        }

        public Layer(String shape, String particle, int everyTicks, int count, double height, double spread) {
            this.shape = shape;
            this.particle = particle;
            this.everyTicks = everyTicks;
            this.count = count;
            this.height = height;
            this.spread = spread;
            this.spreadY = spread;
        }

        public Layer around(double radius, int points, double spin) {
            this.radius = radius;
            this.points = points;
            this.spin = spin;
            return this;
        }
    }

    public static class Effect {
        public Map<String, String> name;
        /** Any one is enough, same conditions as titles. Empty: everyone can wear it. */
        public List<Titles.Condition> unlock = List.of();
        /** Only for those who can use /sora. */
        public boolean adminOnly = false;
        /** Mod ids: the effect is hidden unless all of them are installed. */
        public List<String> requiredMods = List.of();
        public List<Layer> layers = List.of();
        /** The item shown in the /particles menu. Empty: the usual one for the effects Sora ships, a firework star otherwise. */
        public String icon = "";

        public Effect() {
        }

        Effect(String icon, String english, String french, List<Titles.Condition> unlock, Layer... layers) {
            this.icon = icon;
            this.name = Lang.texts(english, french);
            this.unlock = unlock;
            this.layers = List.of(layers);
        }

        public String name(String lang, String id) {
            return Lang.pick(name, lang, id);
        }
    }

    public static class Settings {
        /** Off keeps the first person view clear: only the others see your effect. */
        public boolean showToSelf = true;
        public boolean hideWhenSneaking = false;
        public Map<String, Effect> effects = defaults();
    }

    private static Settings settings = new Settings();
    private static final Map<String, Optional<ParticleOptions>> parsed = new HashMap<>();
    private static final Map<UUID, Vec3> lastPositions = new HashMap<>();

    private ParticleEffects() {
    }

    private static Map<String, Effect> defaults() {
        Map<String, Effect> effects = new LinkedHashMap<>();
        effects.put("flames", new Effect("minecraft:blaze_powder", "&6Flames", "&6Flammes", List.of(),
                new Layer("trail", "minecraft:flame", 1, 2, 0.1, 0.12)));
        effects.put("cherry", new Effect("minecraft:pink_petals", "&dCherry petals", "&dPétales de cerisier", List.of(),
                new Layer("trail", "minecraft:cherry_leaves", 2, 1, 0.3, 0.3)));
        effects.put("hearts", new Effect("minecraft:poppy", "&cHearts", "&cCœurs", List.of(),
                new Layer("aura", "minecraft:heart", 12, 1, 2.3, 0.3)));
        effects.put("music", new Effect("minecraft:note_block", "&aMusic", "&aMusique", List.of(),
                new Layer("aura", "minecraft:note", 10, 1, 2.3, 0.4)));
        effects.put("snow", new Effect("minecraft:snowball", "&fSnow", "&fNeige", List.of(),
                new Layer("aura", "minecraft:snowflake", 4, 2, 2.6, 0.6)));
        effects.put("enchanted", new Effect("minecraft:enchanting_table", "&bEnchanted", "&bEnchanté", List.of(Titles.Condition.hours(10)),
                new Layer("aura", "minecraft:enchant", 3, 4, 1.2, 0.5)));
        effects.put("halo", new Effect("minecraft:gold_nugget", "&eHalo", "&eAuréole", List.of(Titles.Condition.hours(25)),
                new Layer("ring", "minecraft:dust{color:[1.0,0.85,0.25],scale:0.6}", 2, 1, 2.15, 0).around(0.35, 10, 4)));
        effects.put("souls", new Effect("minecraft:soul_lantern", "&3Soul flames", "&3Flammes des âmes", List.of(Titles.Condition.hours(50)),
                new Layer("helix", "minecraft:soul_fire_flame", 2, 1, 0.1, 0).around(0.7, 2, 9)));
        effects.put("witchcraft", new Effect("minecraft:cauldron", "&5Witchcraft", "&5Sorcellerie", List.of(Titles.Condition.advancements(60)),
                new Layer("helix", "minecraft:witch", 3, 1, 0.1, 0).around(0.6, 10, 5),
                new Layer("aura", "minecraft:dust{color:[0.5,0.1,0.7],scale:0.8}", 4, 2, 1.0, 0.4)));
        effects.put("totem", new Effect("minecraft:totem_of_undying", "&6Totem", "&6Totem", List.of(Titles.Condition.hours(150)),
                new Layer("ring", "minecraft:totem_of_undying", 4, 1, 0.1, 0).around(0.9, 14, 3),
                new Layer("aura", "minecraft:end_rod", 10, 1, 1.0, 0.5)));
        Effect leaves = new Effect("minecraft:golden_apple", "&eGolden leaves", "&eFeuilles dorées", List.of(),
                new Layer("trail", "aether:golden_oak_leaves", 2, 1, 0.4, 0.3));
        leaves.requiredMods = List.of("aether");
        effects.put("golden_leaves", leaves);
        Effect portal = new Effect("minecraft:glowstone", "&9Aether portal", "&9Portail de l'Aether", List.of(Titles.Condition.hours(20)),
                new Layer("helix", "aether:aether_portal", 2, 2, 0.1, 0.05).around(0.6, 12, 5));
        portal.requiredMods = List.of("aether");
        effects.put("aether_portal", portal);
        return effects;
    }

    public static void reload() {
        settings = JsonConfig.load("particles.json", Settings.class, Settings::new);
        parsed.clear();
    }

    public static boolean enabled() {
        return SoraConfig.PARTICLES_ENABLED.get();
    }

    /** The effects whose mods are all installed. */
    public static Map<String, Effect> effects() {
        Map<String, Effect> usable = new LinkedHashMap<>();
        settings.effects.forEach((id, effect) -> {
            if (Mods.missing(effect.requiredMods).isEmpty()) {
                usable.put(id, effect);
            }
        });
        return usable;
    }

    public static boolean canWear(ServerPlayer player, Effect effect) {
        if (Permissions.has(player, Permissions.ADMIN)) {
            return true;
        }
        return !effect.adminOnly && Titles.anyMet(effect.unlock, player);
    }

    public static String icon(String id, Effect effect) {
        if (!effect.icon.isEmpty()) {
            return effect.icon;
        }
        Effect shipped = defaults().get(id);
        return shipped != null ? shipped.icon : "minecraft:firework_star";
    }

    /** What unlocks the effect, in words. */
    public static String condition(Effect effect, String lang) {
        return effect.adminOnly ? Lang.get(lang, "sora.particles.staff") : Titles.describe(effect.unlock, lang);
    }

    @Nullable
    public static String worn(ServerPlayer player) {
        return ParticlesData.get(player.server).worn(player.getUUID());
    }

    public static void wear(ServerPlayer player, @Nullable String id) {
        ParticlesData.get(player.server).wear(player.getUUID(), id);
    }

    private static Optional<ParticleOptions> particle(MinecraftServer server, String text) {
        return parsed.computeIfAbsent(text, t -> {
            try {
                return Optional.of(ParticleArgument.readParticle(new StringReader(t), server.registryAccess()));
            } catch (CommandSyntaxException e) {
                Sora.LOGGER.warn("particles.json: '{}' is not a valid particle: {}", t, e.getMessage());
                return Optional.empty();
            }
        });
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        if (!enabled()) {
            return;
        }
        MinecraftServer server = event.getServer();
        try {
            ParticlesData data = ParticlesData.get(server);
            if (data.isEmpty()) {
                return;
            }
            int tick = server.getTickCount();
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                String id = data.worn(player.getUUID());
                if (id == null) {
                    continue;
                }
                Vec3 last = lastPositions.put(player.getUUID(), player.position());
                Effect effect = settings.effects.get(id);
                if (effect == null || !Mods.missing(effect.requiredMods).isEmpty() || player.isSpectator() || player.isInvisible()
                        || (settings.hideWhenSneaking && player.isShiftKeyDown())) {
                    continue;
                }
                boolean moving = last != null && last.distanceToSqr(player.position()) > MOVING;
                for (Layer layer : effect.layers) {
                    if (tick % Math.max(1, layer.everyTicks) != 0 || ("trail".equals(layer.shape) && !moving)) {
                        continue;
                    }
                    particle(server, layer.particle).ifPresent(options -> draw(player, layer, options, tick, settings.showToSelf));
                }
            }
        } catch (RuntimeException e) {
            Sora.LOGGER.error("Sora particles", e);
        }
    }

    /** One layer around a player, seen by them too: for events. */
    public static void show(ServerPlayer player, Layer layer) {
        int tick = player.server.getTickCount();
        if (tick % Math.max(1, layer.everyTicks) == 0) {
            particle(player.server, layer.particle).ifPresent(options -> draw(player, layer, options, tick, true));
        }
    }

    private static void draw(ServerPlayer owner, Layer layer, ParticleOptions options, int tick, boolean toOwner) {
        double x = owner.getX();
        double y = owner.getY() + layer.height;
        double z = owner.getZ();
        double turned = Math.toRadians(layer.spin * tick);
        int points = Math.max(1, layer.points);
        switch (layer.shape.toLowerCase(Locale.ROOT)) {
            case "ring" -> {
                for (int i = 0; i < points; i++) {
                    double a = turned + i * Math.PI * 2 / points;
                    send(owner, toOwner, layer, options, x + Math.cos(a) * layer.radius, y, z + Math.sin(a) * layer.radius);
                }
            }
            case "helix" -> {
                for (int i = 0; i < points; i++) {
                    double t = i / (double) points;
                    double a = turned + t * Math.PI * 2 * layer.turns;
                    send(owner, toOwner, layer, options, x + Math.cos(a) * layer.radius, y + t * layer.rise, z + Math.sin(a) * layer.radius);
                }
            }
            default -> send(owner, toOwner, layer, options, x, y, z);
        }
    }

    private static void send(ServerPlayer owner, boolean toOwner, Layer layer, ParticleOptions options, double x, double y, double z) {
        ServerLevel level = owner.serverLevel();
        for (ServerPlayer viewer : level.players()) {
            if (viewer != owner || toOwner) {
                level.sendParticles(viewer, options, false, x, y, z, layer.count, layer.spread, layer.spreadY, layer.spread, layer.speed);
            }
        }
    }

    @SubscribeEvent
    static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        lastPositions.remove(event.getEntity().getUUID());
    }
}
