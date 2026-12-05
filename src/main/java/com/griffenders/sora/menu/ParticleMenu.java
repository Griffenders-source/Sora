package com.griffenders.sora.menu;

import com.griffenders.sora.particle.ParticleEffects;
import com.griffenders.sora.player.Names;
import com.griffenders.sora.text.Lang;
import com.griffenders.sora.text.Texts;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** /particles as a chest: click an effect to wear it, the barrier to take it off. */
public final class ParticleMenu {
    private static final int PER_PAGE = 45;

    private final List<Map.Entry<String, ParticleEffects.Effect>> effects;
    private int page;

    private ParticleMenu() {
        effects = new ArrayList<>(ParticleEffects.effects().entrySet());
    }

    public static void open(ServerPlayer player) {
        ParticleMenu menu = new ParticleMenu();
        // one row per 9 effects, plus the bottom row for the buttons
        int rows = Math.clamp((menu.effects.size() + 8) / 9, 1, 5) + 1;
        ButtonMenu.open(player, Texts.tr(player, "sora.menu.particles"), rows, menu::fill);
    }

    private void fill(ButtonMenu menu) {
        ServerPlayer player = menu.viewer();
        String lang = Lang.of(player);
        String worn = ParticleEffects.worn(player);
        int perPage = Math.min(PER_PAGE, menu.size() - 9);
        int pages = Math.max(1, (effects.size() + perPage - 1) / perPage);
        page = Math.min(page, pages - 1);

        for (int i = 0; i < perPage && page * perPage + i < effects.size(); i++) {
            String id = effects.get(page * perPage + i).getKey();
            ParticleEffects.Effect effect = effects.get(page * perPage + i).getValue();
            if (id.equals(worn)) {
                menu.set(i, ButtonMenu.glowing(ButtonMenu.named(ButtonMenu.icon(ParticleEffects.icon(id, effect), Items.FIREWORK_STAR),
                        Texts.format(effect.name(lang, id)), List.of(Texts.tr(lang, "sora.menu.particles.worn")))));
            } else if (ParticleEffects.canWear(player, effect)) {
                menu.button(i, ButtonMenu.named(ButtonMenu.icon(ParticleEffects.icon(id, effect), Items.FIREWORK_STAR),
                        Texts.format(effect.name(lang, id)), List.of(Texts.tr(lang, "sora.particles.click"))), () -> {
                    ParticleEffects.wear(player, id);
                    Texts.send(player, "sora.particles.wearing", "name", Texts.format(effect.name(lang, id)));
                    menu.refresh();
                });
            } else {
                menu.set(i, ButtonMenu.named(new ItemStack(Items.GRAY_DYE), Texts.format("&8" + Names.strip(effect.name(lang, id))),
                        List.of(Texts.tr(lang, "sora.menu.particles.locked", "condition", ParticleEffects.condition(effect, lang)))));
            }
        }

        int bottom = menu.size() - 9;
        if (page > 0) {
            menu.button(bottom, ButtonMenu.named(new ItemStack(Items.ARROW), Texts.tr(lang, "sora.menu.previous"), List.of()), () -> {
                page--;
                menu.refresh();
            });
        }
        if (worn != null) {
            menu.button(bottom + 4, ButtonMenu.named(new ItemStack(Items.BARRIER), Texts.tr(lang, "sora.menu.particles.off"), List.of()), () -> {
                ParticleEffects.wear(player, null);
                Texts.send(player, "sora.particles.off");
                menu.refresh();
            });
        }
        if (page < pages - 1) {
            menu.button(bottom + 8, ButtonMenu.named(new ItemStack(Items.ARROW), Texts.tr(lang, "sora.menu.next"), List.of()), () -> {
                page++;
                menu.refresh();
            });
        }
    }
}
