package com.griffenders.sora.menu;

import com.griffenders.sora.bounty.Bounties;
import com.griffenders.sora.text.Lang;
import com.griffenders.sora.text.Texts;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;

/** /bounty as a chest: one sheet per contract, with a progress bar. */
public final class BountyMenu {
    private static final int BAR_LENGTH = 10;

    private BountyMenu() {
    }

    public static void open(ServerPlayer player) {
        int rows = Math.clamp((Bounties.progress(player).size() + 8) / 9, 1, 6);
        ButtonMenu.open(player, Texts.tr(player, "sora.menu.bounties"), rows, BountyMenu::fill);
    }

    private static void fill(ButtonMenu menu) {
        String lang = Lang.of(menu.viewer());
        List<Bounties.Progress> contracts = Bounties.progress(menu.viewer());
        String time = Texts.duration(lang, Bounties.millisLeft());
        for (int i = 0; i < contracts.size(); i++) {
            Bounties.Progress contract = contracts.get(i);
            if (contract.done()) {
                menu.set(i, ButtonMenu.glowing(ButtonMenu.named(new ItemStack(Items.FILLED_MAP), Texts.format("&a" + contract.name()),
                        List.of(Texts.tr(lang, "sora.menu.bounties.done")))));
            } else {
                int filled = contract.percent() * BAR_LENGTH / 100;
                String bar = "&a" + "|".repeat(filled) + "&8" + "|".repeat(BAR_LENGTH - filled);
                menu.set(i, ButtonMenu.named(new ItemStack(Items.PAPER), Texts.format("&f" + contract.name()),
                        List.of(Texts.tr(lang, "sora.menu.bounties.progress", "bar", Texts.format(bar), "percent", contract.percent()),
                                Texts.tr(lang, "sora.menu.bounties.time", "time", time))));
            }
        }
    }
}
