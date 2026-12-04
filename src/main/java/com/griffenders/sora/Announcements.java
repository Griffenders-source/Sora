package com.griffenders.sora;

import com.griffenders.sora.discord.DiscordRelay;
import com.griffenders.sora.text.Msg;
import com.griffenders.sora.text.Texts;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

/** News for everyone: a line in the chat of each player, in their language, and one on Discord. */
public final class Announcements {
    private Announcements() {
    }

    public static void post(MinecraftServer server, Msg message, Msg discord) {
        post(server, message, discord, null);
    }

    /** With a player, the Discord line shows their head. */
    public static void post(MinecraftServer server, Msg message, Msg discord, @Nullable ServerPlayer player) {
        Texts.broadcast(server, lang -> Texts.prefixed(lang, message));
        String text = discord.plain(DiscordRelay.lang()).trim();
        if (player != null) {
            DiscordRelay.event(text, player);
        } else {
            DiscordRelay.event(text);
        }
    }
}
