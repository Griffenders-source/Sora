package com.griffenders.sora.menu;

import com.griffenders.sora.config.SoraConfig;
import com.griffenders.sora.stats.Ranking;
import com.griffenders.sora.text.Lang;
import com.griffenders.sora.text.Texts;
import com.mojang.authlib.properties.PropertyMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ResolvableProfile;

import java.util.List;
import java.util.Optional;

/** /leaderboard as a chest: the heads of the best players, one button per ranking. */
public final class LeaderboardMenu {
    private Ranking ranking = Ranking.PLAYTIME;

    private LeaderboardMenu() {
    }

    public static void open(ServerPlayer player) {
        int rows = (SoraConfig.LEADERBOARD_SIZE.get() + 8) / 9 + 1;
        ButtonMenu.open(player, Texts.tr(player, "sora.menu.leaderboard"), rows, new LeaderboardMenu()::fill);
    }

    private static Item icon(Ranking ranking) {
        return switch (ranking) {
            case PLAYTIME -> Items.CLOCK;
            case DEATHS -> Items.SKELETON_SKULL;
            case ADVANCEMENTS -> Items.KNOWLEDGE_BOOK;
            case SESSIONS -> Items.OAK_DOOR;
            case QUESTS -> Items.WRITABLE_BOOK;
        };
    }

    private void fill(ButtonMenu menu) {
        String lang = Lang.of(menu.viewer());
        List<Ranking.Line> top = ranking.top(menu.viewer().server, Math.min(SoraConfig.LEADERBOARD_SIZE.get(), menu.size() - 9));
        for (int i = 0; i < top.size(); i++) {
            Ranking.Line line = top.get(i);
            ItemStack head = new ItemStack(Items.PLAYER_HEAD);
            head.set(DataComponents.PROFILE, new ResolvableProfile(Optional.of(line.name()), Optional.empty(), new PropertyMap()));
            // looks the skin up in the background, the head changes once it is found
            Items.PLAYER_HEAD.verifyComponentsAfterLoad(head);
            menu.set(i, ButtonMenu.named(head,
                    Texts.tr(lang, "sora.menu.leaderboard.player", "rank_color", Ranking.rankColor(i), "rank", i + 1, "player", line.name()),
                    List.of(Texts.tr(lang, "sora.menu.leaderboard.value", "criterion", Lang.get(lang, ranking.key()),
                            "value", ranking.format(lang, line.value())))));
        }

        List<Ranking> rankings = Ranking.available();
        int bottom = menu.size() - 9 + (9 - rankings.size()) / 2;
        for (int i = 0; i < rankings.size(); i++) {
            Ranking choice = rankings.get(i);
            ItemStack icon = ButtonMenu.named(new ItemStack(icon(choice)),
                    Texts.format("&e" + Lang.get(lang, choice.key())), List.of());
            menu.button(bottom + i, choice == ranking ? ButtonMenu.glowing(icon) : icon, () -> {
                ranking = choice;
                menu.refresh();
            });
        }
    }
}
