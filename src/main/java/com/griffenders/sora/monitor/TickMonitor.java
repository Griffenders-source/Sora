package com.griffenders.sora.monitor;

import com.griffenders.sora.Sora;
import com.griffenders.sora.command.Permissions;
import com.griffenders.sora.config.SoraConfig;
import com.griffenders.sora.discord.DiscordRelay;
import com.griffenders.sora.text.Lang;
import com.griffenders.sora.text.Texts;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.Locale;

@EventBusSubscriber(modid = Sora.MOD_ID)
public final class TickMonitor {
    private static long lastCheck;
    private static int lowChecks;
    private static boolean lagging;

    private TickMonitor() {
    }

    public static double mspt(MinecraftServer server) {
        return server.getAverageTickTimeNanos() / 1_000_000.0;
    }

    public static double tps(MinecraftServer server) {
        double rate = server.tickRateManager().tickrate();
        double mspt = mspt(server);
        return mspt <= 0 ? rate : Math.min(rate, 1000.0 / mspt);
    }

    /** TPS with a colour code: green when close to the target rate, then yellow, then red. */
    public static String coloredTps(MinecraftServer server) {
        double tps = tps(server);
        double ratio = tps / server.tickRateManager().tickrate();
        String color = ratio >= 0.95 ? "&a" : ratio >= 0.75 ? "&e" : "&c";
        return color + format(tps);
    }

    public static String format(double value) {
        return String.format(Locale.ROOT, "%.1f", value);
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        if (!SoraConfig.LAG_ALERT.get()) {
            return;
        }
        long now = System.currentTimeMillis();
        if (now - lastCheck < SoraConfig.LAG_CHECK_SECONDS.get() * 1000L) {
            return;
        }
        lastCheck = now;

        MinecraftServer server = event.getServer();
        // an empty server can lag while saving or pre-generating, nobody cares then
        if (server.getPlayerCount() == 0) {
            lowChecks = 0;
            lagging = false;
            return;
        }

        double tps = tps(server);
        if (tps < SoraConfig.LAG_TPS.get()) {
            if (++lowChecks >= SoraConfig.LAG_CHECKS_BEFORE_ALERT.get() && !lagging) {
                lagging = true;
                alert(server, tps, false);
            }
        } else if (tps >= SoraConfig.LAG_RECOVERY_TPS.get()) {
            lowChecks = 0;
            if (lagging) {
                lagging = false;
                alert(server, tps, true);
            }
        }
    }

    private static void alert(MinecraftServer server, double tps, boolean recovered) {
        String key = recovered ? "sora.lag.recovered" : "sora.lag.alert";
        String mspt = format(mspt(server));
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (Permissions.has(player, Permissions.LAG_ALERTS)) {
                Texts.send(player, key, "tps", format(tps), "mspt", mspt);
            }
        }
        Sora.LOGGER.warn(Texts.plain(Lang.get(Lang.server(), key), "tps", format(tps), "mspt", mspt));
        DiscordRelay.lag(tps, mspt(server), recovered);
    }
}
