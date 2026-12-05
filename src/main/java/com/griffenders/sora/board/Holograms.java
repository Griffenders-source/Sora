package com.griffenders.sora.board;

import com.griffenders.sora.text.Texts;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.Optional;

/**
 * Floating text placed by admins: rules at spawn, a shop sign, a welcome. Plain text display
 * entities, saved with the world like any other entity.
 */
public final class Holograms {
    private static final String TAG = "sora_hologram";
    private static final int LINE_WIDTH = 300;

    private Holograms() {
    }

    /** {@code |} starts a new line, colour codes work. */
    public static Component text(String raw) {
        return Texts.format(raw.replace("|", "\n"));
    }

    public static void create(ServerPlayer player, String raw) {
        Display.TextDisplay display = EntityType.TEXT_DISPLAY.create(player.serverLevel());
        Vec3 pos = player.getEyePosition();
        display.moveTo(pos.x, pos.y, pos.z, 0, 0);
        display.setBillboardConstraints(Display.BillboardConstraints.CENTER);
        display.setLineWidth(LINE_WIDTH);
        display.setText(text(raw));
        display.addTag(TAG);
        player.serverLevel().addFreshEntity(display);
    }

    public static Optional<Display.TextDisplay> closest(ServerPlayer player, double radius) {
        return player.serverLevel().getEntitiesOfClass(Display.TextDisplay.class, player.getBoundingBox().inflate(radius),
                        d -> d.getTags().contains(TAG))
                .stream()
                .min(Comparator.comparingDouble(d -> d.distanceToSqr(player)));
    }
}
