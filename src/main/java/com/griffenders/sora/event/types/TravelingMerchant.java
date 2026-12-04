package com.griffenders.sora.event.types;

import com.griffenders.sora.event.Events;
import com.griffenders.sora.event.SoraEvent;
import com.griffenders.sora.text.Lang;
import com.griffenders.sora.text.Msg;
import com.griffenders.sora.util.Places;
import com.griffenders.sora.util.Rewards;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.WanderingTrader;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** A trader with rare goods sets up camp near a player for a couple of hours. */
public class TravelingMerchant extends SoraEvent<TravelingMerchant.Settings> {
    public static class Trade {
        public int emeralds;
        public String item;
        public int count = 1;
        public int maxUses = 1;

        public Trade() {
        }

        Trade(int emeralds, String item, int count, int maxUses) {
            this.emeralds = emeralds;
            this.item = item;
            this.count = count;
            this.maxUses = maxUses;
        }
    }

    public static class Settings extends SoraEvent.Settings {
        public int minDistance = 80;
        public int maxDistance = 150;
        public int offers = 6;
        public List<Trade> trades = List.of(
                new Trade(24, "minecraft:totem_of_undying", 1, 2),
                new Trade(32, "minecraft:enchanted_golden_apple", 1, 2),
                new Trade(16, "minecraft:netherite_scrap", 1, 3),
                new Trade(10, "minecraft:diamond", 4, 3),
                new Trade(12, "minecraft:shulker_shell", 2, 3),
                new Trade(48, "minecraft:elytra", 1, 1),
                new Trade(12, "minecraft:experience_bottle", 32, 3),
                new Trade(8, "minecraft:name_tag", 1, 3),
                new Trade(20, "minecraft:heart_of_the_sea", 1, 1),
                new Trade(6, "minecraft:saddle", 1, 2));

        Settings() {
            durationMinutes = 120;
        }
    }

    private UUID trader;

    public TravelingMerchant() {
        super("traveling_merchant", Settings.class, Settings::new);
    }

    @Override
    public BossEvent.BossBarColor color() {
        return BossEvent.BossBarColor.YELLOW;
    }

    @Override
    public Msg start(MinecraftServer server) throws CannotStart {
        ServerLevel level = server.overworld();
        RandomSource random = level.getRandom();
        List<ServerPlayer> players = level.players();
        if (players.isEmpty()) {
            throw new CannotStart("nobody_in_overworld");
        }
        ServerPlayer near = players.get(random.nextInt(players.size()));
        double angle = random.nextDouble() * Math.PI * 2;
        int distance = settings.minDistance + random.nextInt(Math.max(1, settings.maxDistance - settings.minDistance + 1));
        int x = near.getBlockX() + (int) (Math.cos(angle) * distance);
        int z = near.getBlockZ() + (int) (Math.sin(angle) * distance);
        BlockPos pos = Places.dryGroundNear(level, x, z, 60, 12, random)
                .or(() -> Places.dryGroundNear(level, near.getBlockX(), near.getBlockZ(), 30, 8, random))
                .orElseThrow(() -> new CannotStart("no_ground"));

        WanderingTrader merchant = EntityType.WANDERING_TRADER.create(level);
        if (merchant == null) {
            throw new CannotStart("trader_failed");
        }
        merchant.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, random.nextFloat() * 360, 0);
        merchant.setNoAi(true);
        merchant.setInvulnerable(true);
        merchant.setPersistenceRequired();
        merchant.setDespawnDelay(0);
        merchant.setCustomName(Component.literal(Lang.get(Lang.server(), "sora.event.traveling_merchant.npc")));
        merchant.setCustomNameVisible(true);
        merchant.getOffers().clear();
        merchant.getOffers().addAll(pickOffers(random));
        Events.own(merchant);

        keepLoaded(level, pos);
        level.addFreshEntity(merchant);
        trader = merchant.getUUID();
        location = pos;
        return new Msg("sora.event.at", "x", pos.getX(), "y", pos.getY(), "z", pos.getZ());
    }

    private List<MerchantOffer> pickOffers(RandomSource random) {
        List<Trade> pool = new ArrayList<>(settings.trades);
        List<MerchantOffer> offers = new ArrayList<>();
        while (!pool.isEmpty() && offers.size() < settings.offers) {
            Trade trade = pool.remove(random.nextInt(pool.size()));
            Rewards.stack(new Rewards.Entry(trade.item, trade.count)).ifPresent(stack -> offers.add(new MerchantOffer(
                    new ItemCost(Items.EMERALD, Math.max(1, Math.min(64, trade.emeralds))), stack, trade.maxUses, 0, 0)));
        }
        return offers;
    }

    @Override
    public Msg stop(MinecraftServer server) {
        Entity merchant = trader != null ? server.overworld().getEntity(trader) : null;
        if (merchant != null) {
            merchant.discard();
        }
        trader = null;
        return new Msg("sora.event.traveling_merchant.gone");
    }
}
