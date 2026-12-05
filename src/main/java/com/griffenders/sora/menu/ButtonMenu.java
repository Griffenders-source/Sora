package com.griffenders.sora.menu;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Unit;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * A chest whose items are buttons. The client only sees a vanilla chest and moves items on its
 * own, so after every click the server sends the real contents back.
 */
public class ButtonMenu extends ChestMenu {
    private final ServerPlayer viewer;
    private final SimpleContainer contents;
    private final Consumer<ButtonMenu> fill;
    private final Map<Integer, Runnable> actions = new HashMap<>();

    private ButtonMenu(int id, ServerPlayer viewer, SimpleContainer contents, int rows, Consumer<ButtonMenu> fill) {
        super(type(rows), id, viewer.getInventory(), contents, rows);
        this.viewer = viewer;
        this.contents = contents;
        this.fill = fill;
        refresh();
    }

    public static void open(ServerPlayer player, Component title, int rows, Consumer<ButtonMenu> fill) {
        int clamped = Math.clamp(rows, 1, 6);
        player.openMenu(new SimpleMenuProvider((id, inventory, p) ->
                new ButtonMenu(id, player, new SimpleContainer(clamped * 9), clamped, fill), title));
    }

    private static MenuType<ChestMenu> type(int rows) {
        return switch (rows) {
            case 1 -> MenuType.GENERIC_9x1;
            case 2 -> MenuType.GENERIC_9x2;
            case 3 -> MenuType.GENERIC_9x3;
            case 4 -> MenuType.GENERIC_9x4;
            case 5 -> MenuType.GENERIC_9x5;
            default -> MenuType.GENERIC_9x6;
        };
    }

    public ServerPlayer viewer() {
        return viewer;
    }

    public int size() {
        return contents.getContainerSize();
    }

    public void refresh() {
        contents.clearContent();
        actions.clear();
        fill.accept(this);
    }

    public void set(int slot, ItemStack icon) {
        if (slot >= 0 && slot < size()) {
            contents.setItem(slot, icon);
        }
    }

    public void button(int slot, ItemStack icon, Runnable action) {
        if (slot >= 0 && slot < size()) {
            contents.setItem(slot, icon);
            actions.put(slot, action);
        }
    }

    @Override
    public void clicked(int slot, int button, ClickType type, Player player) {
        Runnable action = type == ClickType.PICKUP || type == ClickType.QUICK_MOVE ? actions.get(slot) : null;
        sendAllDataToRemote();
        if (action != null) {
            action.run();
        }
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean canDragTo(Slot slot) {
        return false;
    }

    @Override
    public boolean stillValid(Player player) {
        return true;
    }

    /** An item from its id, or the fallback when the id is unknown (a mod removed, a typo). */
    public static ItemStack icon(String id, Item fallback) {
        ResourceLocation location = ResourceLocation.tryParse(id == null ? "" : id);
        Item item = location == null ? Items.AIR : BuiltInRegistries.ITEM.get(location);
        return new ItemStack(item == Items.AIR ? fallback : item);
    }

    public static ItemStack named(ItemStack stack, Component name, List<Component> lore) {
        stack.set(DataComponents.ITEM_NAME, name);
        // lore is purple and italic unless told otherwise
        stack.set(DataComponents.LORE, new ItemLore(lore.stream()
                .map(line -> (Component) Component.empty().withStyle(s -> s.withColor(ChatFormatting.GRAY).withItalic(false)).append(line))
                .toList()));
        stack.set(DataComponents.HIDE_ADDITIONAL_TOOLTIP, Unit.INSTANCE);
        return stack;
    }

    public static ItemStack glowing(ItemStack stack) {
        stack.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
        return stack;
    }
}
