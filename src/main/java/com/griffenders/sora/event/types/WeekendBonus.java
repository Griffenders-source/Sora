package com.griffenders.sora.event.types;

import com.griffenders.sora.Sora;
import com.griffenders.sora.discord.DiscordRelay;
import com.griffenders.sora.event.Events;
import com.griffenders.sora.event.EventsData;
import com.griffenders.sora.event.SoraEvent;
import com.griffenders.sora.text.Msg;
import com.griffenders.sora.text.Texts;
import com.griffenders.sora.util.Effects;
import com.griffenders.sora.util.Weekdays;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerXpEvent;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

/** Not random: every week at a fixed time, with a heads-up on Discord earlier that day. */
@EventBusSubscriber(modid = Sora.MOD_ID)
public class WeekendBonus extends SoraEvent<WeekendBonus.Settings> {
    public static final String ID = "weekend_bonus";
    private static final int EFFECT_REFRESH_SECONDS = 15;

    public static class Settings extends SoraEvent.Settings {
        public String day = "SATURDAY";
        public int startHour = 20;
        public int endHour = 22;
        /** Hour of the Discord heads-up, -1 for none. */
        public int noticeHour = 12;
        public int xpLevels = 3;
        public int xpEveryMinutes = 15;
        /** Experience from orbs is multiplied by this while the bonus runs. 1: unchanged. */
        public double xpMultiplier = 2.0;
        public List<Effects.Entry> effects = List.of(new Effects.Entry("minecraft:luck", 0));

        Settings() {
            durationMinutes = 120;
            weight = 0;
        }
    }

    public WeekendBonus() {
        super(ID, Settings.class, Settings::new);
    }

    @Override
    public BossEvent.BossBarColor color() {
        return BossEvent.BossBarColor.YELLOW;
    }

    @Override
    public boolean scheduled() {
        return true;
    }

    @Override
    public Msg intro() {
        double xp = settings.xpMultiplier;
        return new Msg("sora.event.weekend_bonus.intro", "levels", settings.xpLevels, "minutes", settings.xpEveryMinutes,
                "xp", xp == Math.rint(xp) ? String.valueOf((long) xp) : String.valueOf(xp));
    }

    /** Called every second while players are online. */
    public void checkSchedule(MinecraftServer server) {
        LocalDateTime now = LocalDateTime.now();
        if (now.getDayOfWeek() != Weekdays.parse(settings.day, DayOfWeek.SATURDAY)) {
            return;
        }
        String today = now.toLocalDate().toString();
        EventsData data = EventsData.get(server);

        if (settings.noticeHour >= 0 && now.getHour() >= settings.noticeHour && now.getHour() < settings.startHour
                && !today.equals(data.weekendNotice)) {
            data.weekendNotice = today;
            data.setDirty();
            DiscordRelay.event(new Msg("sora.discord.weekend_notice",
                    "start", settings.startHour, "end", settings.endHour, "intro", intro()).plain(DiscordRelay.lang()));
        }

        if (Events.current() == null && now.getHour() >= settings.startHour && now.getHour() < settings.endHour
                && !today.equals(data.weekendDone)) {
            data.weekendDone = today;
            data.setDirty();
            try {
                Events.launch(server, this, true);
                long end = LocalDate.now().atTime(settings.endHour, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
                Events.extendUntil(end);
            } catch (CannotStart e) {
                Sora.LOGGER.debug("Weekend bonus not started: {}", e.getMessage());
            }
        }
    }

    @Override
    public void tick(MinecraftServer server) {
        List<ServerPlayer> players = server.getPlayerList().getPlayers();
        if (every(EFFECT_REFRESH_SECONDS)) {
            players.forEach(p -> Effects.apply(p, settings.effects, (EFFECT_REFRESH_SECONDS + 25) * 20));
        }
        if (settings.xpEveryMinutes > 0 && elapsedSeconds() > 0 && every(settings.xpEveryMinutes * 60)) {
            players.forEach(p -> p.giveExperienceLevels(settings.xpLevels));
            Texts.broadcast(server, lang -> Texts.prefixed(lang, "sora.event.weekend_bonus.levels", "levels", settings.xpLevels));
        }
    }

    @Override
    public Msg stop(MinecraftServer server) {
        return new Msg("sora.event.weekend_bonus.end");
    }

    @SubscribeEvent
    static void onXp(PlayerXpEvent.XpChange event) {
        if (Events.current() instanceof WeekendBonus bonus && event.getAmount() > 0 && bonus.settings.xpMultiplier != 1) {
            event.setAmount((int) Math.round(event.getAmount() * Math.max(0, bonus.settings.xpMultiplier)));
        }
    }
}
