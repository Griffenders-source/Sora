package com.griffenders.sora.player;

import com.griffenders.sora.Sora;
import com.griffenders.sora.config.SoraConfig;
import com.griffenders.sora.text.Lang;
import com.griffenders.sora.text.Texts;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/** The name of a player floating where they died, until they come back or a few minutes pass. */
@EventBusSubscriber(modid = Sora.MOD_ID)
public final class GraveMarkers {
    private static final String TAG = "sora_grave";
    private static final double PICKUP_DISTANCE = 3;

    private record Grave(UUID owner, ResourceKey<Level> dimension, Vec3 pos, long until) {
    }

    private static final Map<UUID, Grave> graves = new HashMap<>();

    private GraveMarkers() {
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onDeath(LivingDeathEvent event) {
        int minutes = SoraConfig.GRAVE_MINUTES.get();
        if (minutes <= 0 || event.isCanceled() || !(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        ServerLevel level = player.serverLevel();
        Display.TextDisplay display = EntityType.TEXT_DISPLAY.create(level);
        Vec3 pos = player.position().add(0, 1, 0);
        display.moveTo(pos.x, pos.y, pos.z, 0, 0);
        display.setBillboardConstraints(Display.BillboardConstraints.CENTER);
        // everyone sees the same text, so the server language
        display.setText(Texts.tr(Lang.server(), "sora.grave", "player", Names.of(player)));
        display.addTag(TAG);
        graves.put(display.getUUID(), new Grave(player.getUUID(), level.dimension(), pos, level.getGameTime() + minutes * 1200L));
        level.addFreshEntity(display);
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (graves.isEmpty() || server.getTickCount() % 20 != 0) {
            return;
        }
        long now = server.overworld().getGameTime();
        Iterator<Map.Entry<UUID, Grave>> it = graves.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Grave> entry = it.next();
            Grave grave = entry.getValue();
            ServerPlayer owner = server.getPlayerList().getPlayer(grave.owner());
            boolean back = owner != null && owner.isAlive() && owner.level().dimension() == grave.dimension()
                    && owner.position().distanceTo(grave.pos()) < PICKUP_DISTANCE;
            if (!back && now < grave.until()) {
                continue;
            }
            ServerLevel level = server.getLevel(grave.dimension());
            Entity display = level == null ? null : level.getEntity(entry.getKey());
            if (display != null) {
                display.discard();
            }
            it.remove();
        }
    }

    // markers left over from before a restart, or whose chunk was unloaded when they ran out
    @SubscribeEvent
    static void onJoin(EntityJoinLevelEvent event) {
        Entity entity = event.getEntity();
        if (!event.getLevel().isClientSide() && entity.getTags().contains(TAG) && !graves.containsKey(entity.getUUID())) {
            event.setCanceled(true);
        }
    }
}
