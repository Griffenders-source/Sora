package com.griffenders.sora.player;

import com.griffenders.sora.Sora;
import com.griffenders.sora.config.SoraConfig;
import com.griffenders.sora.discord.DiscordRelay;
import com.griffenders.sora.stats.PlayerStats;
import com.griffenders.sora.stats.StatsData;
import com.griffenders.sora.text.Lang;
import com.griffenders.sora.text.Texts;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

import java.time.Instant;
import java.time.LocalDate;
import java.time.MonthDay;
import java.time.ZoneId;

@EventBusSubscriber(modid = Sora.MOD_ID)
public final class Welcome {
    private Welcome() {
    }

    // after the stats, which create the player's entry
    @SubscribeEvent(priority = EventPriority.LOW)
    static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        String name = player.getGameProfile().getName();
        boolean first = player.getStats().getValue(Stats.CUSTOM.get(Stats.LEAVE_GAME)) == 0;
        if (first ? SoraConfig.WELCOME_FIRST.get() : SoraConfig.WELCOME_BACK.get()) {
            Texts.send(player, first ? "sora.welcome.first" : "sora.welcome.back", "player", name);
        }
        if (first && SoraConfig.WELCOME_ANNOUNCE.get()) {
            for (ServerPlayer other : player.server.getPlayerList().getPlayers()) {
                if (other != player) {
                    Texts.send(other, "sora.welcome.new_player", "player", name);
                }
            }
        }
        if (SoraConfig.ANNIVERSARY.get()) {
            anniversary(player);
        }
    }

    private static void anniversary(ServerPlayer player) {
        StatsData data = StatsData.get(player.server);
        PlayerStats stats = data.get(player.getUUID()).orElse(null);
        if (stats == null || stats.firstSeen() == 0) {
            return;
        }
        LocalDate today = LocalDate.now();
        LocalDate first = Instant.ofEpochMilli(stats.firstSeen()).atZone(ZoneId.systemDefault()).toLocalDate();
        int years = today.getYear() - first.getYear();
        if (years < 1 || stats.anniversaryYear() >= today.getYear()) {
            return;
        }
        MonthDay day = MonthDay.from(first);
        if (!day.isValidYear(today.getYear())) {
            day = MonthDay.of(2, 28);
        }
        if (!day.equals(MonthDay.from(today))) {
            return;
        }
        stats.setAnniversaryYear(today.getYear());
        data.setDirty();

        String name = player.getGameProfile().getName();
        Texts.broadcast(player.server, lang -> Texts.tr(lang, "sora.anniversary", "player", name, "years", years));
        String lang = DiscordRelay.lang();
        DiscordRelay.event(Texts.plain(Lang.get(lang, "sora.discord.anniversary"), "player", name, "years", years), player);
    }
}
