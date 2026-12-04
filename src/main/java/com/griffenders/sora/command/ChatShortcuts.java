package com.griffenders.sora.command;

import com.griffenders.sora.Sora;
import com.griffenders.sora.config.SoraConfig;
import com.griffenders.sora.text.Texts;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.ServerChatEvent;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * "!stats" typed in chat runs /stats, for players used to a chat bot. The message is not
 * shown to the others, and runs with the player's own permissions.
 */
@EventBusSubscriber(modid = Sora.MOD_ID)
public final class ChatShortcuts {
    private static final String HELP = "@help";

    private ChatShortcuts() {
    }

    private static Map<String, String> shortcuts() {
        Map<String, String> map = new LinkedHashMap<>();
        for (String line : SoraConfig.CHAT_COMMAND_ALIASES.get()) {
            int eq = line.indexOf('=');
            map.put(line.substring(0, eq).trim().toLowerCase(Locale.ROOT), line.substring(eq + 1).trim());
        }
        return map;
    }

    // before the Discord relay, which then never sees the message
    @SubscribeEvent(priority = EventPriority.HIGH)
    static void onChat(ServerChatEvent event) {
        String text = event.getRawText().trim();
        if (!SoraConfig.CHAT_COMMANDS.get() || !text.startsWith("!")) {
            return;
        }
        int space = text.indexOf(' ');
        String typed = (space < 0 ? text : text.substring(0, space)).toLowerCase(Locale.ROOT);
        Map<String, String> shortcuts = shortcuts();
        String command = shortcuts.get(typed);
        if (command == null) {
            return;
        }
        event.setCanceled(true);
        ServerPlayer player = event.getPlayer();
        if (command.equals(HELP)) {
            Texts.send(player, "sora.chat_commands.help", "shortcuts", String.join(" ", shortcuts.keySet()));
            return;
        }
        String args = space < 0 ? "" : text.substring(space);
        player.server.getCommands().performPrefixedCommand(player.createCommandSourceStack(), command + args);
    }
}
