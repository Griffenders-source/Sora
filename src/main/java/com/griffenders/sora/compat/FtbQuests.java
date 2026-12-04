package com.griffenders.sora.compat;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.fml.ModList;

import java.util.Optional;

/**
 * FTB Quests is optional. Everything that touches its classes lives in FtbQuestsAccess,
 * which is never loaded when the mod is missing.
 */
public final class FtbQuests {
    private static final boolean LOADED = ModList.get().isLoaded("ftbquests");

    private FtbQuests() {
    }

    public static boolean loaded() {
        return LOADED;
    }

    /** Quests completed by the player's team, or -1 when unknown. */
    public static int completed(ServerPlayer player) {
        return LOADED ? FtbQuestsAccess.completed(player) : -1;
    }

    /** @param questId the id shown by FTB Quests, e.g. 2A3F7C9D11E05B42 */
    public static boolean isCompleted(ServerPlayer player, String questId) {
        return LOADED && FtbQuestsAccess.isCompleted(player, questId);
    }

    public static Optional<Component> questTitle(String questId) {
        return LOADED ? FtbQuestsAccess.title(questId) : Optional.empty();
    }
}
