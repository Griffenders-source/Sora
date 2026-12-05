package com.griffenders.sora.menu;

import com.griffenders.sora.goal.CommunityGoals;
import com.griffenders.sora.text.Lang;
import com.griffenders.sora.text.Texts;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;

/** /goal as a chest: the goal with its progress, and a button to deliver for deliver goals. */
public final class GoalMenu {
    private static final int GOAL_SLOT = 11;
    private static final int DEPOSIT_SLOT = 15;

    private GoalMenu() {
    }

    public static void open(ServerPlayer player) {
        ButtonMenu.open(player, Texts.tr(player, "sora.menu.goal"), 3, GoalMenu::fill);
    }

    private static void fill(ButtonMenu menu) {
        ServerPlayer player = menu.viewer();
        String lang = Lang.of(player);
        CommunityGoals.Goal goal = CommunityGoals.current(player.server);
        if (goal == null) {
            menu.set(GOAL_SLOT + 2, ButtonMenu.named(new ItemStack(Items.BARRIER), Texts.tr(lang, "sora.goal.none"), List.of()));
            return;
        }
        ItemStack icon = goal.delivers() && goal.item != null && !goal.item.startsWith("#")
                ? ButtonMenu.icon(goal.item, Items.CHEST)
                : new ItemStack(goal.delivers() ? Items.CHEST : Items.BEACON);
        menu.set(GOAL_SLOT, ButtonMenu.named(icon, Texts.format(goal.name(lang)),
                CommunityGoals.status(player.server, lang, player)));
        if (goal.delivers()) {
            menu.button(DEPOSIT_SLOT, ButtonMenu.named(new ItemStack(Items.HOPPER), Texts.tr(lang, "sora.menu.goal.deposit"),
                    List.of()), () -> {
                // the command already says what was taken or why nothing was
                player.server.getCommands().performPrefixedCommand(player.createCommandSourceStack(), "goal deposit");
                menu.refresh();
            });
        }
    }
}
