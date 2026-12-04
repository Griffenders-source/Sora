package com.griffenders.sora.compat;

import dev.ftb.mods.ftbquests.quest.Quest;
import dev.ftb.mods.ftbquests.quest.QuestObjectBase;
import dev.ftb.mods.ftbquests.quest.ServerQuestFile;
import dev.ftb.mods.ftbquests.quest.TeamData;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

final class FtbQuestsAccess {
    private FtbQuestsAccess() {
    }

    static int completed(ServerPlayer player) {
        Optional<ServerQuestFile> file = ServerQuestFile.getInstance();
        Optional<TeamData> team = file.flatMap(f -> f.getTeamData(player));
        if (team.isEmpty()) {
            return -1;
        }
        int[] count = {0};
        file.get().forAllQuests(quest -> {
            if (team.get().isCompleted(quest)) {
                count[0]++;
            }
        });
        return count[0];
    }

    static boolean isCompleted(ServerPlayer player, String questId) {
        Quest quest = quest(questId);
        return quest != null && ServerQuestFile.getInstance()
                .flatMap(f -> f.getTeamData(player))
                .map(team -> team.isCompleted(quest))
                .orElse(false);
    }

    static Optional<Component> title(String questId) {
        return Optional.ofNullable(quest(questId)).map(Quest::getTitle);
    }

    @Nullable
    private static Quest quest(String questId) {
        long id;
        try {
            id = QuestObjectBase.parseCodeString(questId.trim());
        } catch (NumberFormatException e) {
            return null;
        }
        return ServerQuestFile.getInstance().map(f -> f.getQuest(id)).orElse(null);
    }
}
