package com.griffenders.sora;

import com.griffenders.sora.bounty.Bounties;
import com.griffenders.sora.challenge.DailyChallenge;
import com.griffenders.sora.config.DiscordConfig;
import com.griffenders.sora.config.SoraConfig;
import com.griffenders.sora.event.Events;
import com.griffenders.sora.goal.CommunityGoals;
import com.griffenders.sora.holiday.Holidays;
import com.griffenders.sora.hunt.Hunt;
import com.griffenders.sora.text.Lang;
import com.griffenders.sora.title.Titles;
import com.griffenders.sora.treasure.TreasureHunt;
import com.mojang.logging.LogUtils;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import org.slf4j.Logger;

import java.nio.file.Path;

@Mod(Sora.MOD_ID)
public class Sora {
    public static final String MOD_ID = "sora";
    public static final Logger LOGGER = LogUtils.getLogger();

    public Sora(ModContainer container) {
        container.registerConfig(ModConfig.Type.COMMON, SoraConfig.SPEC, "sora/server.toml");
        container.registerConfig(ModConfig.Type.COMMON, DiscordConfig.SPEC, "sora/discord.toml");
        Lang.load();
        // before the other start handlers, which may already need the settings
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, Sora::onServerStarted);
    }

    public static Path configDir() {
        return FMLPaths.CONFIGDIR.get().resolve(MOD_ID);
    }

    private static void onServerStarted(ServerStartedEvent event) {
        reloadSettings();
    }

    /** Reads every JSON file in config/sora/ again, writing the missing ones with their defaults. */
    public static void reloadSettings() {
        Events.reload();
        DailyChallenge.reload();
        TreasureHunt.reload();
        Titles.reload();
        CommunityGoals.reload();
        Holidays.reload();
        Bounties.reload();
        Hunt.reload();
    }
}
