package com.griffenders.sora.event;

import com.griffenders.sora.Announcements;
import com.griffenders.sora.Sora;
import com.griffenders.sora.bounty.Bounties;
import com.griffenders.sora.challenge.DailyChallenge;
import com.griffenders.sora.config.SoraConfig;
import com.griffenders.sora.event.types.BloodMoon;
import com.griffenders.sora.event.types.CursedDungeon;
import com.griffenders.sora.event.types.CustomEvent;
import com.griffenders.sora.event.types.FishingContest;
import com.griffenders.sora.event.types.HauntedNight;
import com.griffenders.sora.event.types.LuckyDay;
import com.griffenders.sora.event.types.Meteors;
import com.griffenders.sora.event.types.StarShower;
import com.griffenders.sora.event.types.TravelingMerchant;
import com.griffenders.sora.event.types.WeekendBonus;
import com.griffenders.sora.event.types.WorldBoss;
import com.griffenders.sora.goal.CommunityGoals;
import com.griffenders.sora.holiday.Holidays;
import com.griffenders.sora.hunt.Hunt;
import com.griffenders.sora.map.MapMarkers;
import com.griffenders.sora.progress.ServerProgress;
import com.griffenders.sora.summary.WeeklySummary;
import com.griffenders.sora.text.Lang;
import com.griffenders.sora.text.Msg;
import com.griffenders.sora.text.Texts;
import com.griffenders.sora.treasure.TreasureHunt;
import com.griffenders.sora.util.ConsoleCommands;
import com.griffenders.sora.util.Places;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.Entity;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.ItemFishedEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

@EventBusSubscriber(modid = Sora.MOD_ID)
public final class Events {
    /** Entities spawned by events carry this tag, so leftovers from a crash can be cleaned up. */
    private static final String ENTITY_TAG = "sora_event";

    private static final Map<String, SoraEvent<?>> EVENTS = new LinkedHashMap<>();
    private static final long JOIN_MESSAGE_DELAY_MS = 8000;

    @Nullable
    private static SoraEvent<?> current;
    private static long startedAt;
    private static long endsAt;
    @Nullable
    private static ServerBossEvent bossBar;
    private static final Map<UUID, Long> joinedAt = new HashMap<>();
    private static final Map<UUID, Long> pendingWelcome = new HashMap<>();
    private static final Set<UUID> ownedEntities = new HashSet<>();

    static {
        register(new BloodMoon());
        register(new TravelingMerchant());
        register(new FishingContest());
        register(new StarShower());
        register(new LuckyDay());
        register(new HauntedNight());
        register(new CursedDungeon());
        register(new Meteors());
        register(new WorldBoss());
        register(new WeekendBonus());
    }

    private Events() {
    }

    private static void register(SoraEvent<?> event) {
        EVENTS.put(event.id(), event);
    }

    /** The events whose mods are all installed: the others don't exist as far as anyone can tell. */
    public static Collection<SoraEvent<?>> all() {
        return EVENTS.values().stream().filter(e -> e.missingMods().isEmpty()).toList();
    }

    public static Optional<SoraEvent<?>> byId(String id) {
        SoraEvent<?> event = EVENTS.get(id);
        return event != null && event.missingMods().isEmpty() ? Optional.of(event) : Optional.empty();
    }

    /** Known, but left out because a mod it needs is not installed. */
    public static boolean waitsForMods(String id) {
        SoraEvent<?> event = EVENTS.get(id);
        return event != null && !event.missingMods().isEmpty();
    }

    @Nullable
    public static SoraEvent<?> current() {
        return current;
    }

    public static long millisLeft() {
        return Math.max(0, endsAt - System.currentTimeMillis());
    }

    /** Ends the running event at the next second, e.g. when the chest has been looted. */
    public static void endSoon() {
        endsAt = Math.min(endsAt, System.currentTimeMillis());
    }

    public static void extendUntil(long time) {
        endsAt = time;
    }

    public static void reload() {
        EVENTS.values().removeIf(e -> e instanceof CustomEvent);
        for (CustomEvent custom : CustomEvent.load()) {
            if (EVENTS.containsKey(custom.id())) {
                Sora.LOGGER.warn("events/custom/{}.json has the name of a built-in event and is ignored", custom.id());
            } else {
                register(custom);
            }
        }
        EVENTS.values().forEach(SoraEvent::reload);
    }

    /** Entities from events are remembered, so they can be told apart from leftovers. */
    public static void own(Entity entity) {
        entity.addTag(ENTITY_TAG);
        ownedEntities.add(entity.getUUID());
    }

    private static boolean isDusk(MinecraftServer server) {
        long time = server.overworld().getDayTime() % 24000;
        return time >= 12500 && time <= 14000;
    }

    private static boolean isNight(MinecraftServer server) {
        long time = server.overworld().getDayTime() % 24000;
        return time >= 12500 && time < 23000;
    }

    public static void launch(MinecraftServer server, SoraEvent<?> event, boolean force) throws SoraEvent.CannotStart {
        if (current != null) {
            throw new SoraEvent.CannotStart("busy");
        }
        if (server.getPlayerCount() == 0) {
            throw new SoraEvent.CannotStart("nobody_online");
        }
        if (!event.settings().enabled) {
            throw new SoraEvent.CannotStart("disabled");
        }
        if (event.nightOnly() && !force && !isDusk(server)) {
            throw new SoraEvent.CannotStart("dusk_only");
        }
        if (!force && SoraConfig.EVENT_REQUIREMENTS.get()) {
            if (server.getPlayerCount() < event.settings().minPlayers) {
                throw new SoraEvent.CannotStart("not_enough_players");
            }
            // game time, unlike the time of day, can't be moved back by /time set
            if (server.overworld().getGameTime() / 24000 < event.settings().minWorldDays) {
                throw new SoraEvent.CannotStart("world_too_young");
            }
            if (ServerProgress.level(server) < event.settings().minServerLevel) {
                throw new SoraEvent.CannotStart("server_level");
            }
        }
        event.location = null;
        event.elapsed = 0;
        current = event;
        forced = force;
        startedAt = System.currentTimeMillis();
        endsAt = startedAt + TimeUnit.MINUTES.toMillis(event.settings().durationMinutes);
        Msg extra;
        try {
            extra = event.start(server);
        } catch (SoraEvent.CannotStart | RuntimeException e) {
            current = null;
            event.releaseChunk(server.overworld());
            WorldChanges.undo(server);
            throw e;
        }
        ConsoleCommands.run(server, event.settings().startCommands);

        if (event.silent()) {
            Sora.LOGGER.info("Event {} started quietly", event.id());
            return;
        }
        EventsData data = EventsData.get(server);
        data.weekEvents++;
        data.setDirty();

        if (SoraConfig.EVENT_BOSS_BAR.get()) {
            bossBar = new ServerBossEvent(event.name().in(Lang.server()), event.color(), BossEvent.BossBarOverlay.PROGRESS);
            server.getPlayerList().getPlayers().forEach(bossBar::addPlayer);
        }
        Announcements.post(server,
                new Msg("sora.event.started", "name", event.name(), "intro", event.intro(), "extra", extra),
                new Msg("sora.discord.event_started", "name", event.name(), "intro", event.intro(), "extra", extra));
        if (SoraConfig.EVENT_SOUND.get()) {
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                player.playNotifySound(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.MASTER, 0.6f, 1f);
            }
        }
        if (event.location() != null) {
            MapMarkers.eventStarted(server, event.name().plain(Lang.server()), event.location());
        }
        Sora.LOGGER.info("Event {} started", event.id());
    }

    public static void finish(MinecraftServer server, boolean serverStopping) {
        SoraEvent<?> event = current;
        if (event == null) {
            return;
        }
        Msg outcome = stop(server, event);
        WorldChanges.undo(server);
        event.releaseChunk(server.overworld());
        current = null;
        ownedEntities.clear();
        MapMarkers.eventEnded(server);
        if (bossBar != null) {
            bossBar.removeAllPlayers();
            bossBar = null;
        }

        EventsData data = EventsData.get(server);
        int min = SoraConfig.EVENT_PAUSE_MIN.get();
        int max = Math.max(min, SoraConfig.EVENT_PAUSE_MAX.get());
        int pause = min + server.overworld().getRandom().nextInt(max - min + 1);
        data.nextEventAt = System.currentTimeMillis() + TimeUnit.MINUTES.toMillis(pause);
        data.setDirty();

        if (event.silent() || serverStopping) {
            return;
        }
        Announcements.post(server,
                new Msg("sora.event.ended", "name", event.name(), "result", outcome),
                new Msg("sora.discord.event_ended", "name", event.name(), "result", outcome));
    }

    private static Msg stop(MinecraftServer server, SoraEvent<?> event) {
        try {
            Msg result = event.stop(server);
            ConsoleCommands.run(server, event.settings().endCommands);
            return result;
        } catch (RuntimeException e) {
            Sora.LOGGER.error("Event {} failed to stop cleanly", event.id(), e);
            return Msg.NONE;
        }
    }

    @SubscribeEvent
    static void onServerStarted(ServerStartedEvent event) {
        current = null;
        joinedAt.clear();
        pendingWelcome.clear();
        MinecraftServer server = event.getServer();
        EventsData data = EventsData.get(server);
        if (data.eventChest != null) {
            Places.removeChest(server.overworld(), data.eventChest);
            data.eventChest = null;
            data.setDirty();
        }
        WorldChanges.undo(server);
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    static void onServerStopping(ServerStoppingEvent event) {
        finish(event.getServer(), true);
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        try {
            if (current != null) {
                current.gameTick(server);
            }
            if (server.getTickCount() % 20 == 0) {
                tickSecond(server);
            }
        } catch (RuntimeException e) {
            Sora.LOGGER.error("Sora events", e);
        }
    }

    private static boolean forced;

    private static void tickSecond(MinecraftServer server) {
        long now = System.currentTimeMillis();
        welcomePlayers(server, now);

        if (current != null) {
            // a night event forced during the day runs its full time
            if (current.nightOnly() && !forced && !isNight(server)) {
                endSoon();
            } else {
                current.tick(server);
                current.elapsed++;
            }
            if (bossBar != null) {
                long total = Math.max(1, endsAt - startedAt);
                bossBar.setProgress(Math.max(0f, Math.min(1f, (endsAt - now) / (float) total)));
            }
            if (now >= endsAt || server.getPlayerCount() == 0) {
                finish(server, false);
            }
        }
        if (server.getPlayerCount() == 0) {
            return;
        }

        WeekendBonus weekend = (WeekendBonus) EVENTS.get(WeekendBonus.ID);
        if (weekend.settings().enabled) {
            weekend.checkSchedule(server);
        }
        if (current == null && SoraConfig.EVENTS_ENABLED.get()) {
            maybeStartRandom(server, now);
        }
    }

    private static void maybeStartRandom(MinecraftServer server, long now) {
        if (now < EventsData.get(server).nextEventAt) {
            return;
        }
        long minOnline = TimeUnit.MINUTES.toMillis(SoraConfig.EVENT_MIN_ONLINE.get());
        if (joinedAt.values().stream().noneMatch(t -> now - t >= minOnline)) {
            return;
        }
        RandomSource random = server.overworld().getRandom();
        // checked every second: 1 chance in (average wait in seconds)
        if (random.nextInt(SoraConfig.EVENT_AVERAGE_WAIT.get() * 60) != 0) {
            return;
        }
        boolean dusk = isDusk(server);
        List<SoraEvent<?>> candidates = new ArrayList<>(all().stream()
                .filter(e -> e.settings().enabled && e.settings().weight > 0 && !e.scheduled() && e.nightOnly() == dusk)
                .toList());
        // weighted order without replacement: the first one that can start wins
        Map<SoraEvent<?>, Double> keys = new HashMap<>();
        candidates.forEach(e -> keys.put(e, -Math.log(1 - random.nextDouble()) / e.settings().weight));
        candidates.sort(Comparator.comparingDouble(keys::get));
        for (SoraEvent<?> event : candidates) {
            try {
                launch(server, event, false);
                return;
            } catch (SoraEvent.CannotStart e) {
                Sora.LOGGER.debug("Event {} skipped: {}", event.id(), e.getMessage());
            }
        }
    }

    @SubscribeEvent
    static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            long now = System.currentTimeMillis();
            joinedAt.put(player.getUUID(), now);
            pendingWelcome.put(player.getUUID(), now + JOIN_MESSAGE_DELAY_MS);
            if (bossBar != null) {
                bossBar.addPlayer(player);
            }
        }
    }

    @SubscribeEvent
    static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            joinedAt.remove(player.getUUID());
            pendingWelcome.remove(player.getUUID());
            if (bossBar != null) {
                bossBar.removePlayer(player);
            }
        }
    }

    /** A few seconds after joining (once the chat has calmed down): what's going on today. */
    private static void welcomePlayers(MinecraftServer server, long now) {
        pendingWelcome.entrySet().removeIf(entry -> {
            if (now < entry.getValue()) {
                return false;
            }
            ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
            if (player != null) {
                if (current != null && !current.silent()) {
                    player.sendSystemMessage(Texts.prefixed(Lang.of(player), "sora.event.running", "name", current.name()));
                }
                Holidays.tell(player);
                DailyChallenge.tell(player);
                Bounties.tell(player);
                CommunityGoals.tell(player);
                TreasureHunt.tell(player);
                Hunt.tell(player);
                WeeklySummary.tell(player);
            }
            return true;
        });
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onDeath(LivingDeathEvent event) {
        if (current != null && event.getSource().getEntity() instanceof ServerPlayer killer) {
            current.onKill(killer, event.getEntity());
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onFished(ItemFishedEvent event) {
        if (current != null && event.getEntity() instanceof ServerPlayer player) {
            current.onFish(player, event.getDrops().size());
        }
    }

    /** Leftovers of an event cut short by a crash: merchants and guardians that should be gone. */
    @SubscribeEvent
    static void onEntityJoin(EntityJoinLevelEvent event) {
        Entity entity = event.getEntity();
        if (!event.getLevel().isClientSide() && entity.getTags().contains(ENTITY_TAG) && !ownedEntities.contains(entity.getUUID())) {
            event.setCanceled(true);
        }
    }
}
