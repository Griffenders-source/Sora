package com.griffenders.sora.stats;

import com.griffenders.sora.Sora;
import com.griffenders.sora.config.SoraConfig;
import net.minecraft.advancements.DisplayInfo;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stat;
import net.minecraft.world.scores.criteria.ObjectiveCriteria;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.AdvancementEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

@EventBusSubscriber(modid = Sora.MOD_ID)
public final class StatsTracker {
    // playtime of running sessions is written to the world every few minutes,
    // so a crash costs at most that much
    private static final long FLUSH_INTERVAL_MS = TimeUnit.MINUTES.toMillis(5);

    private static final Map<UUID, Long> sessionStarts = new HashMap<>();
    private static long lastFlush;

    private StatsTracker() {
    }

    public static boolean enabled() {
        return SoraConfig.STATS_ENABLED.get();
    }

    public static long playtime(UUID uuid, PlayerStats stats) {
        Long start = sessionStarts.get(uuid);
        return stats.savedPlaytime() + (start != null ? System.currentTimeMillis() - start : 0);
    }

    /** A vanilla statistic by its scoreboard name, e.g. minecraft.killed:minecraft.zombie */
    public static Optional<Stat<?>> vanillaStat(String name) {
        return name == null ? Optional.empty()
                : ObjectiveCriteria.byName(name).filter(c -> c instanceof Stat<?>).map(c -> (Stat<?>) c);
    }

    @SubscribeEvent
    static void onServerStarted(ServerStartedEvent event) {
        sessionStarts.clear();
        lastFlush = System.currentTimeMillis();
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!enabled() || !(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        long now = System.currentTimeMillis();
        StatsData data = StatsData.get(player.server);
        PlayerStats stats = data.getOrCreate(player.getUUID(), player.getGameProfile().getName());
        stats.name = player.getGameProfile().getName();
        stats.sessions++;
        stats.lastSeen = now;
        sessionStarts.put(player.getUUID(), now);
        data.setDirty();
    }

    @SubscribeEvent
    static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            closeSession(player.server, player.getUUID(), true);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onDeath(LivingDeathEvent event) {
        if (enabled() && event.getEntity() instanceof ServerPlayer player) {
            StatsData data = StatsData.get(player.server);
            data.getOrCreate(player.getUUID(), player.getGameProfile().getName()).deaths++;
            data.setDirty();
        }
    }

    @SubscribeEvent
    static void onAdvancement(AdvancementEvent.AdvancementEarnEvent event) {
        boolean announced = event.getAdvancement().value().display()
                .map(DisplayInfo::shouldAnnounceChat)
                .orElse(false);
        if (enabled() && announced && event.getEntity() instanceof ServerPlayer player) {
            StatsData data = StatsData.get(player.server);
            data.getOrCreate(player.getUUID(), player.getGameProfile().getName()).advancements++;
            data.setDirty();
        }
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        long now = System.currentTimeMillis();
        if (now - lastFlush >= FLUSH_INTERVAL_MS) {
            lastFlush = now;
            for (UUID uuid : Map.copyOf(sessionStarts).keySet()) {
                closeSession(event.getServer(), uuid, false);
            }
        }
    }

    @SubscribeEvent
    static void onServerStopping(ServerStoppingEvent event) {
        for (UUID uuid : Map.copyOf(sessionStarts).keySet()) {
            closeSession(event.getServer(), uuid, true);
        }
    }

    /** Stops counting playtime as of {@code since}, for an AFK player. */
    public static void pause(MinecraftServer server, UUID uuid, long since) {
        Long start = sessionStarts.remove(uuid);
        if (start == null) {
            return;
        }
        StatsData data = StatsData.get(server);
        // if a flush happened while the player was idle, those few minutes stay counted
        data.get(uuid).ifPresent(stats -> stats.playtimeMs += Math.max(0, since - start));
        data.setDirty();
    }

    public static void resume(UUID uuid) {
        if (enabled()) {
            sessionStarts.putIfAbsent(uuid, System.currentTimeMillis());
        }
    }

    /** Adds the time played since the last flush. The session goes on unless {@code end} is set. */
    private static void closeSession(MinecraftServer server, UUID uuid, boolean end) {
        Long start = end ? sessionStarts.remove(uuid) : sessionStarts.get(uuid);
        if (start == null) {
            return;
        }
        long now = System.currentTimeMillis();
        StatsData data = StatsData.get(server);
        data.get(uuid).ifPresent(stats -> {
            stats.playtimeMs += now - start;
            stats.lastSeen = now;
        });
        if (!end) {
            sessionStarts.put(uuid, now);
        }
        data.setDirty();
    }
}
