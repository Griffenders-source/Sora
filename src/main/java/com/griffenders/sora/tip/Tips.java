package com.griffenders.sora.tip;

import com.griffenders.sora.Sora;
import com.griffenders.sora.text.Lang;
import com.griffenders.sora.text.Texts;
import com.griffenders.sora.util.JsonConfig;
import net.minecraft.server.MinecraftServer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.List;
import java.util.Map;

/** A short tip in chat every few minutes, so players find the commands without reading a wiki. */
@EventBusSubscriber(modid = Sora.MOD_ID)
public final class Tips {
    public static class Settings {
        public boolean enabled = true;
        public int everyMinutes = 15;
        /** Otherwise in the order of the list. */
        public boolean random = false;
        public List<Map<String, String>> tips = List.of(
                Lang.texts("&f/menu &7shows everything there is to do.", "&f/menu &7montre tout ce qu'il y a à faire."),
                Lang.texts("&f/particles &7to wear a particle effect.", "&f/particles &7pour porter un effet de particules."),
                Lang.texts("&f/challenge &7shows today's challenge.", "&f/challenge &7affiche le défi du jour."),
                Lang.texts("&f/leaderboard &7to see who plays the most.", "&f/leaderboard &7pour voir qui joue le plus."),
                Lang.texts("&f/goal &7shows what the whole server is working on together.", "&f/goal &7montre l'objectif commun du serveur."),
                Lang.texts("&f/bounty &7lists this week's bounties.", "&f/bounty &7liste les primes de la semaine."),
                Lang.texts("Log in every day: the daily reward gets better with the streak.",
                        "Connecte-toi chaque jour : la récompense grandit avec la série."),
                Lang.texts("&f/rank &7shows your title and the next one.", "&f/rank &7affiche ton titre et le suivant."));
    }

    private static Settings settings = new Settings();
    private static int next;

    private Tips() {
    }

    public static void reload() {
        settings = JsonConfig.load("tips.json", Settings.class, Settings::new);
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        int interval = Math.max(1, settings.everyMinutes) * 60 * 20;
        if (!settings.enabled || settings.tips.isEmpty() || server.getTickCount() % interval != 0
                || server.getPlayerList().getPlayerCount() == 0) {
            return;
        }
        int index = settings.random ? server.overworld().getRandom().nextInt(settings.tips.size()) : next++ % settings.tips.size();
        Map<String, String> tip = settings.tips.get(index);
        Texts.broadcast(server, lang -> Texts.tr(lang, "sora.tip", "text", Texts.format(Lang.pick(tip, lang, ""))));
    }
}
