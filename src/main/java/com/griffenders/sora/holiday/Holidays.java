package com.griffenders.sora.holiday;

import com.griffenders.sora.Announcements;
import com.griffenders.sora.Sora;
import com.griffenders.sora.config.SoraConfig;
import com.griffenders.sora.event.Events;
import com.griffenders.sora.event.SoraEvent;
import com.griffenders.sora.text.Lang;
import com.griffenders.sora.text.Msg;
import com.griffenders.sora.text.Texts;
import com.griffenders.sora.util.Effects;
import com.griffenders.sora.util.JsonConfig;
import com.griffenders.sora.util.Rewards;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.MonthDay;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** Halloween, Christmas and the like, from the real calendar. */
@EventBusSubscriber(modid = Sora.MOD_ID)
public final class Holidays {
    private static final int CHECK_EVERY_TICKS = 20 * 30;
    private static final int EFFECT_TICKS = 20 * 45;
    // reasons worth trying again a bit later; anything else means the event cannot run today
    private static final Set<String> RETRY_LATER = Set.of("busy", "nobody_online", "dusk_only");

    public static class Holiday {
        public String id;
        public Map<String, String> name;
        /** Month and day, e.g. "12-24". Can go over the new year: from 12-31 to 01-01. */
        public String from;
        public String to;
        /** Shown in game when players join, and on Discord on the first day. */
        public Map<String, String> message;
        /** Event started once a day while the holiday lasts. Empty: none. */
        public String event = "";
        /** Given once to each player. */
        public List<Rewards.Entry> gift = List.of();
        /** Kept on everyone online while the holiday lasts. */
        public List<Effects.Entry> effects = List.of();

        public Holiday() {
        }

        Holiday(String id, String from, String to, String english, String french, String messageEn, String messageFr) {
            this.id = id;
            this.from = from;
            this.to = to;
            this.name = Lang.texts(english, french);
            this.message = Lang.texts(messageEn, messageFr);
        }

        Holiday event(String event) {
            this.event = event;
            return this;
        }

        Holiday gift(Rewards.Entry... gift) {
            this.gift = List.of(gift);
            return this;
        }

        public String name(String lang) {
            return Lang.pick(name, lang, id);
        }

        String message(String lang) {
            return Lang.pick(message, lang, "");
        }

        Optional<MonthDay[]> dates() {
            if (from == null || to == null) {
                return Optional.empty();
            }
            try {
                return Optional.of(new MonthDay[]{MonthDay.parse("--" + from), MonthDay.parse("--" + to)});
            } catch (DateTimeException e) {
                return Optional.empty();
            }
        }

        boolean isOn(LocalDate date) {
            return dates().map(d -> {
                MonthDay today = MonthDay.from(date);
                return d[0].isAfter(d[1])
                        ? !today.isBefore(d[0]) || !today.isAfter(d[1])
                        : !today.isBefore(d[0]) && !today.isAfter(d[1]);
            }).orElse(false);
        }

        /** The year the holiday started: still last year on the 1st of January of a New Year holiday. */
        int season(LocalDate date) {
            MonthDay[] d = dates().orElseThrow();
            return d[0].isAfter(d[1]) && MonthDay.from(date).isBefore(d[0]) ? date.getYear() - 1 : date.getYear();
        }
    }

    public static class Settings {
        public List<Holiday> holidays = List.of(
                new Holiday("halloween", "10-30", "11-01", "Halloween", "Halloween",
                        "&6Happy Halloween! &7Nights are haunted, stay close to the light.",
                        "&6Joyeux Halloween ! &7Les nuits sont hantées, restez près de la lumière.")
                        .event("haunted_night")
                        .gift(new Rewards.Entry("minecraft:pumpkin_pie", 4), new Rewards.Entry("minecraft:jack_o_lantern", 2)),
                new Holiday("christmas", "12-24", "12-26", "Christmas", "Noël",
                        "&cMerry Christmas! &7A gift is waiting in your inventory.",
                        "&cJoyeux Noël ! &7Un cadeau t'attend dans ton inventaire.")
                        .event("star_shower")
                        .gift(new Rewards.Entry("minecraft:cake", 1), new Rewards.Entry("minecraft:cookie", 16), new Rewards.Entry("minecraft:diamond", 2)),
                new Holiday("new_year", "12-31", "01-01", "New Year", "Nouvel an",
                        "&eHappy New Year! &7Fireworks are on the house.",
                        "&eBonne année ! &7Les feux d'artifice sont offerts.")
                        .event("lucky_day")
                        .gift(new Rewards.Entry("minecraft:firework_rocket", 32)),
                new Holiday("valentines_day", "02-14", "02-14", "Valentine's Day", "Saint-Valentin",
                        "&dHappy Valentine's Day!", "&dJoyeuse Saint-Valentin !")
                        .gift(new Rewards.Entry("minecraft:poppy", 6), new Rewards.Entry("minecraft:cake", 1)),
                new Holiday("april_fools", "04-01", "04-01", "April Fools' Day", "1er avril",
                        "&7Nothing unusual today. Really.", "&7Rien de spécial aujourd'hui. Vraiment.")
                        .gift(new Rewards.Entry("minecraft:pufferfish", 1)));
    }

    private static Settings settings = new Settings();

    private Holidays() {
    }

    public static void reload() {
        settings = JsonConfig.load("holidays.json", Settings.class, Settings::new);
    }

    public static List<Holiday> today() {
        if (!SoraConfig.HOLIDAYS_ENABLED.get()) {
            return List.of();
        }
        LocalDate date = LocalDate.now();
        List<Holiday> on = new ArrayList<>();
        for (Holiday holiday : settings.holidays) {
            if (holiday.id != null && holiday.isOn(date)) {
                on.add(holiday);
            }
        }
        return on;
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % CHECK_EVERY_TICKS != 0) {
            return;
        }
        try {
            tick(server);
        } catch (RuntimeException e) {
            Sora.LOGGER.error("Sora holidays", e);
        }
    }

    private static void tick(MinecraftServer server) {
        LocalDate date = LocalDate.now();
        for (Holiday holiday : today()) {
            HolidayData data = HolidayData.get(server);
            String season = holiday.id + ":" + holiday.season(date);
            if (data.markDone("announce:" + season)) {
                Object name = Msg.localized(holiday::name);
                Object message = Msg.localized(holiday::message);
                Announcements.post(server,
                        new Msg("sora.holiday.started", "name", name, "message", message),
                        new Msg("sora.discord.holiday", "name", name, "message", message));
            }
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                Effects.apply(player, holiday.effects, EFFECT_TICKS);
                if (!holiday.gift.isEmpty() && data.markDone("gift:" + season + ":" + player.getUUID())) {
                    List<ItemStack> gift = holiday.gift.stream().flatMap(e -> Rewards.stack(e).stream()).toList();
                    Rewards.give(player, gift);
                    Texts.send(player, "sora.holiday.gift", "name", Texts.format(holiday.name(Lang.of(player))), "items", Rewards.describe(gift));
                }
            }
            startEvent(server, data, holiday, date);
        }
    }

    private static void startEvent(MinecraftServer server, HolidayData data, Holiday holiday, LocalDate date) {
        if (holiday.event == null || holiday.event.isEmpty() || data.isDone("event:" + holiday.id + ":" + date)) {
            return;
        }
        SoraEvent<?> event = Events.byId(holiday.event).orElse(null);
        if (event == null) {
            if (!Events.waitsForMods(holiday.event)) {
                Sora.LOGGER.warn("holidays.json: unknown event '{}' for {}", holiday.event, holiday.id);
            }
            data.markDone("event:" + holiday.id + ":" + date);
            return;
        }
        try {
            Events.launch(server, event, false);
            data.markDone("event:" + holiday.id + ":" + date);
        } catch (SoraEvent.CannotStart e) {
            if (!RETRY_LATER.contains(e.getMessage())) {
                Sora.LOGGER.info("Holiday event {} could not start today: {}", holiday.event, e.getMessage());
                data.markDone("event:" + holiday.id + ":" + date);
            }
        }
    }

    public static void tell(ServerPlayer player) {
        String lang = Lang.of(player);
        for (Holiday holiday : today()) {
            player.sendSystemMessage(Texts.prefixed(lang, "sora.holiday.today",
                    "name", Texts.format(holiday.name(lang)), "message", Texts.format(holiday.message(lang))));
        }
    }
}
