package com.griffenders.sora.util;

import com.griffenders.sora.Sora;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Commands written by the admin in the JSON files, run as the console. They are what lets Sora
 * reach any other mod: money, quests, kits, titles... {player} is the player's name, and with a
 * player @s, ~ ~ ~ and execute work as if they had typed it.
 */
public final class ConsoleCommands {
    private ConsoleCommands() {
    }

    public static void run(MinecraftServer server, List<String> commands, @Nullable ServerPlayer player) {
        if (commands == null || commands.isEmpty()) {
            return;
        }
        CommandSourceStack source = server.createCommandSourceStack().withSuppressedOutput();
        if (player != null) {
            source = source.withEntity(player).withPosition(player.position()).withRotation(player.getRotationVector())
                    .withLevel(player.serverLevel());
        }
        for (String command : commands) {
            String line = command.startsWith("/") ? command.substring(1) : command;
            if (player != null) {
                line = line.replace("{player}", player.getGameProfile().getName()).replace("{uuid}", player.getStringUUID());
            }
            try {
                server.getCommands().performPrefixedCommand(source, line);
            } catch (RuntimeException e) {
                Sora.LOGGER.warn("Command '{}' from a Sora config failed: {}", line, e.getMessage());
            }
        }
    }

    public static void run(MinecraftServer server, List<String> commands) {
        run(server, commands, null);
    }
}
