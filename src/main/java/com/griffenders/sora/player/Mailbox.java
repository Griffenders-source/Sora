package com.griffenders.sora.player;

import com.griffenders.sora.Sora;
import com.griffenders.sora.util.Rewards;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Rewards for players who were offline when they won them, given at their next login. */
@EventBusSubscriber(modid = Sora.MOD_ID)
public final class Mailbox extends SavedData {
    private static final String FILE = "sora_mailbox";

    private record Parcel(List<ItemStack> items, int levels, List<String> commands) {
    }

    private final Map<UUID, List<Parcel>> parcels = new HashMap<>();

    private static Mailbox get(MinecraftServer server) {
        return server.overworld().getDataStorage()
                .computeIfAbsent(new SavedData.Factory<>(Mailbox::new, Mailbox::load), FILE);
    }

    public static void send(MinecraftServer server, UUID player, List<ItemStack> items, int levels, List<String> commands) {
        ServerPlayer online = server.getPlayerList().getPlayer(player);
        if (online != null) {
            Rewards.grant(online, items, levels, commands);
            return;
        }
        Mailbox mailbox = get(server);
        mailbox.parcels.computeIfAbsent(player, u -> new ArrayList<>()).add(new Parcel(List.copyOf(items), levels, List.copyOf(commands)));
        mailbox.setDirty();
    }

    @SubscribeEvent
    static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        Mailbox mailbox = get(player.server);
        List<Parcel> waiting = mailbox.parcels.remove(player.getUUID());
        if (waiting != null) {
            mailbox.setDirty();
            waiting.forEach(parcel -> Rewards.grant(player, parcel.items(), parcel.levels(), parcel.commands()));
        }
    }

    private static Mailbox load(CompoundTag tag, HolderLookup.Provider registries) {
        Mailbox mailbox = new Mailbox();
        CompoundTag all = tag.getCompound("parcels");
        for (String key : all.getAllKeys()) {
            List<Parcel> list = new ArrayList<>();
            for (Tag t : all.getList(key, Tag.TAG_COMPOUND)) {
                CompoundTag p = (CompoundTag) t;
                List<ItemStack> items = new ArrayList<>();
                for (Tag item : p.getList("items", Tag.TAG_COMPOUND)) {
                    ItemStack.parse(registries, item).ifPresent(items::add);
                }
                List<String> commands = new ArrayList<>();
                p.getList("commands", Tag.TAG_STRING).forEach(c -> commands.add(c.getAsString()));
                list.add(new Parcel(items, p.getInt("levels"), commands));
            }
            mailbox.parcels.put(UUID.fromString(key), list);
        }
        return mailbox;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        CompoundTag all = new CompoundTag();
        parcels.forEach((uuid, list) -> {
            ListTag parcelTags = new ListTag();
            for (Parcel parcel : list) {
                CompoundTag p = new CompoundTag();
                ListTag items = new ListTag();
                parcel.items().forEach(stack -> items.add(stack.save(registries)));
                p.put("items", items);
                p.putInt("levels", parcel.levels());
                ListTag commands = new ListTag();
                parcel.commands().forEach(c -> commands.add(StringTag.valueOf(c)));
                p.put("commands", commands);
                parcelTags.add(p);
            }
            all.put(uuid.toString(), parcelTags);
        });
        tag.put("parcels", all);
        return tag;
    }
}
