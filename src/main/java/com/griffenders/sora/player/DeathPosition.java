package com.griffenders.sora.player;

import com.griffenders.sora.Sora;
import com.griffenders.sora.config.SoraConfig;
import com.griffenders.sora.text.Texts;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

@EventBusSubscriber(modid = Sora.MOD_ID)
public final class DeathPosition {
    private DeathPosition() {
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onDeath(LivingDeathEvent event) {
        if (SoraConfig.DEATH_POSITION.get() && event.getEntity() instanceof ServerPlayer player) {
            BlockPos pos = player.blockPosition();
            Texts.send(player, "sora.death.position", "x", pos.getX(), "y", pos.getY(), "z", pos.getZ(),
                    "dimension", player.level().dimension().location().getPath());
        }
    }
}
