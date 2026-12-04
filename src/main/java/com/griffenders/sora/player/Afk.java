package com.griffenders.sora.player;

import com.griffenders.sora.Sora;
import com.griffenders.sora.config.SoraConfig;
import com.griffenders.sora.stats.StatsTracker;
import com.griffenders.sora.text.Lang;
import com.griffenders.sora.text.Texts;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.CommandEvent;
import net.neoforged.neoforge.event.ServerChatEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/**
 * A player is AFK after a while without turning their head, chatting or using a command.
 * Moving is not enough: water streams and AFK pools move players around too.
 */
@EventBusSubscriber(modid = Sora.MOD_ID)
public final class Afk {
    private static final class Activity {
        float yRot;
        float xRot;
        long lastActive;
        boolean afk;

        Activity(ServerPlayer player, long now) {
            yRot = player.getYRot();
            xRot = player.getXRot();
            lastActive = now;
        }
    }

    private static final Map<UUID, Activity> players = new HashMap<>();

    private Afk() {
    }

    public static boolean isAfk(ServerPlayer player) {
        Activity activity = players.get(player.getUUID());
        return activity != null && activity.afk;
    }

    @SubscribeEvent
    static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            players.put(player.getUUID(), new Activity(player, System.currentTimeMillis()));
        }
    }

    @SubscribeEvent
    static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        players.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % 20 != 0) {
            return;
        }
        long now = System.currentTimeMillis();
        boolean enabled = SoraConfig.AFK_ENABLED.get();
        long limit = TimeUnit.MINUTES.toMillis(SoraConfig.AFK_MINUTES.get());
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            Activity activity = players.computeIfAbsent(player.getUUID(), uuid -> new Activity(player, now));
            if (player.getYRot() != activity.yRot || player.getXRot() != activity.xRot) {
                activity.yRot = player.getYRot();
                activity.xRot = player.getXRot();
                active(player, activity, now);
            } else if (!enabled && activity.afk) {
                back(player, activity);
            } else if (enabled && !activity.afk && now - activity.lastActive >= limit) {
                away(player, activity);
            }
        }
    }

    // also told about cancelled messages, like !shortcuts
    @SubscribeEvent(receiveCanceled = true)
    static void onChat(ServerChatEvent event) {
        active(event.getPlayer());
    }

    @SubscribeEvent
    static void onCommand(CommandEvent event) {
        if (event.getParseResults().getContext().getSource().getEntity() instanceof ServerPlayer player) {
            active(player);
        }
    }

    private static void active(ServerPlayer player) {
        Activity activity = players.get(player.getUUID());
        if (activity != null) {
            active(player, activity, System.currentTimeMillis());
        }
    }

    private static void active(ServerPlayer player, Activity activity, long now) {
        activity.lastActive = now;
        if (activity.afk) {
            back(player, activity);
        }
    }

    private static void away(ServerPlayer player, Activity activity) {
        activity.afk = true;
        if (SoraConfig.AFK_PAUSE_PLAYTIME.get()) {
            StatsTracker.pause(player.server, player.getUUID(), activity.lastActive);
        }
        player.refreshTabListName();
        if (SoraConfig.AFK_ANNOUNCE.get()) {
            Texts.broadcast(player.server, "sora.afk.away", "player", player.getGameProfile().getName());
        }
    }

    private static void back(ServerPlayer player, Activity activity) {
        activity.afk = false;
        StatsTracker.resume(player.getUUID());
        player.refreshTabListName();
        if (SoraConfig.AFK_ANNOUNCE.get()) {
            Texts.broadcast(player.server, "sora.afk.back", "player", player.getGameProfile().getName());
        }
    }

    @SubscribeEvent
    static void onTabListName(PlayerEvent.TabListNameFormat event) {
        if (!SoraConfig.AFK_TAB_TAG.get() || !(event.getEntity() instanceof ServerPlayer player) || !isAfk(player)) {
            return;
        }
        Component name = event.getDisplayName() != null
                ? event.getDisplayName()
                : Component.literal(player.getGameProfile().getName());
        event.setDisplayName(name.copy().append(Texts.tr(Lang.server(), "sora.afk.tag")));
    }
}
