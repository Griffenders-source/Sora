package com.griffenders.sora.event;

import com.griffenders.sora.player.Names;
import com.griffenders.sora.text.Texts;
import com.griffenders.sora.util.JsonConfig;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/** /event vote: when enough of the players online are bored, a random event starts now. */
public final class EventVote {
    public static class Settings {
        public boolean enabled = true;
        /** Share of the players online who must vote: 0.5 is half of them. */
        public double share = 0.5;
        /** Time between two events started by a vote. */
        public int cooldownMinutes = 60;
        /** Votes older than this are forgotten. */
        public int votesLastMinutes = 10;
    }

    private static Settings settings = new Settings();
    private static final Set<UUID> votes = new HashSet<>();
    private static long firstVote;
    private static long lastLaunch;

    private EventVote() {
    }

    public static void reload() {
        settings = JsonConfig.load("vote.json", Settings.class, Settings::new);
    }

    /** The text key of the answer. */
    public static String vote(ServerPlayer player) {
        MinecraftServer server = player.server;
        long now = System.currentTimeMillis();
        if (!settings.enabled) {
            return "sora.vote.disabled";
        }
        if (Events.current() != null) {
            return "sora.vote.running";
        }
        if (now - lastLaunch < TimeUnit.MINUTES.toMillis(settings.cooldownMinutes)) {
            return "sora.vote.cooldown";
        }
        if (votes.isEmpty() || now - firstVote > TimeUnit.MINUTES.toMillis(settings.votesLastMinutes)) {
            votes.clear();
            firstVote = now;
        }
        if (!votes.add(player.getUUID())) {
            return "sora.vote.already";
        }
        int online = server.getPlayerList().getPlayerCount();
        int needed = Math.max(1, (int) Math.ceil(online * settings.share));
        String name = Names.of(player);
        int count = votes.size();
        Texts.broadcast(server, lang -> Texts.tr(lang, "sora.vote.cast", "player", name, "votes", count, "needed", needed));
        if (count >= needed && launchRandom(server)) {
            votes.clear();
            lastLaunch = now;
        }
        return "sora.vote.counted";
    }

    private static boolean launchRandom(MinecraftServer server) {
        List<SoraEvent<?>> candidates = new ArrayList<>(Events.all().stream()
                .filter(e -> e.settings().enabled && e.settings().weight > 0 && !e.scheduled())
                .toList());
        while (!candidates.isEmpty()) {
            int total = candidates.stream().mapToInt(e -> e.settings().weight).sum();
            int pick = server.overworld().getRandom().nextInt(total);
            SoraEvent<?> chosen = candidates.get(0);
            for (SoraEvent<?> e : candidates) {
                pick -= e.settings().weight;
                if (pick < 0) {
                    chosen = e;
                    break;
                }
            }
            try {
                Events.launch(server, chosen, false);
                return true;
            } catch (SoraEvent.CannotStart e) {
                candidates.remove(chosen);
            }
        }
        Texts.broadcast(server, lang -> Texts.tr(lang, "sora.vote.nothing"));
        return false;
    }
}
