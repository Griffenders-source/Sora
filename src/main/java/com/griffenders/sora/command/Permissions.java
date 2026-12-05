package com.griffenders.sora.command;

import com.griffenders.sora.Sora;
import com.griffenders.sora.config.SoraConfig;
import com.griffenders.sora.player.Roles;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.server.permission.PermissionAPI;
import net.neoforged.neoforge.server.permission.events.PermissionGatherEvent;
import net.neoforged.neoforge.server.permission.nodes.PermissionNode;
import net.neoforged.neoforge.server.permission.nodes.PermissionTypes;

/**
 * Permission nodes, so LuckPerms and the like can manage Sora. Without a permission mod,
 * the operator levels from the config decide.
 */
@EventBusSubscriber(modid = Sora.MOD_ID)
public final class Permissions {
    public static final PermissionNode<Boolean> STATS = node("command.stats", SoraConfig.PLAYER_COMMAND_LEVEL);
    public static final PermissionNode<Boolean> LEADERBOARD = node("command.leaderboard", SoraConfig.PLAYER_COMMAND_LEVEL);
    public static final PermissionNode<Boolean> SEEN = node("command.seen", SoraConfig.PLAYER_COMMAND_LEVEL);
    public static final PermissionNode<Boolean> ARENA = node("command.arena", SoraConfig.PLAYER_COMMAND_LEVEL);
    public static final PermissionNode<Boolean> MENU = node("command.menu", SoraConfig.PLAYER_COMMAND_LEVEL);
    public static final PermissionNode<Boolean> PROGRESS = node("command.progress", SoraConfig.PLAYER_COMMAND_LEVEL);
    public static final PermissionNode<Boolean> TPS = node("command.tps", SoraConfig.PLAYER_COMMAND_LEVEL);
    public static final PermissionNode<Boolean> MAP = node("command.map", SoraConfig.PLAYER_COMMAND_LEVEL);
    public static final PermissionNode<Boolean> EVENT = node("command.event", SoraConfig.PLAYER_COMMAND_LEVEL);
    public static final PermissionNode<Boolean> CHALLENGE = node("command.challenge", SoraConfig.PLAYER_COMMAND_LEVEL);
    public static final PermissionNode<Boolean> TREASURE = node("command.treasure", SoraConfig.PLAYER_COMMAND_LEVEL);
    public static final PermissionNode<Boolean> RANK = node("command.rank", SoraConfig.PLAYER_COMMAND_LEVEL);
    public static final PermissionNode<Boolean> SUMMARY = node("command.summary", SoraConfig.PLAYER_COMMAND_LEVEL);
    public static final PermissionNode<Boolean> PLACE = node("command.place", SoraConfig.PLAYER_COMMAND_LEVEL);
    public static final PermissionNode<Boolean> GOAL = node("command.goal", SoraConfig.PLAYER_COMMAND_LEVEL);
    public static final PermissionNode<Boolean> BOUNTY = node("command.bounty", SoraConfig.PLAYER_COMMAND_LEVEL);
    public static final PermissionNode<Boolean> HUNT = node("command.hunt", SoraConfig.PLAYER_COMMAND_LEVEL);
    public static final PermissionNode<Boolean> PARTICLES = node("command.particles", SoraConfig.PLAYER_COMMAND_LEVEL);
    public static final PermissionNode<Boolean> NICK = node("command.nick", SoraConfig.PLAYER_COMMAND_LEVEL);
    public static final PermissionNode<Boolean> NICK_COLORS = node("nick.colors", SoraConfig.ADMIN_COMMAND_LEVEL);
    public static final PermissionNode<Boolean> ADMIN = node("command.admin", SoraConfig.ADMIN_COMMAND_LEVEL);
    public static final PermissionNode<Boolean> LAG_ALERTS = node("lag_alerts", SoraConfig.ADMIN_COMMAND_LEVEL);

    private Permissions() {
    }

    private static PermissionNode<Boolean> node(String name, ModConfigSpec.IntValue level) {
        return new PermissionNode<>(Sora.MOD_ID, name, PermissionTypes.BOOLEAN,
                (player, uuid, context) -> player != null && player.hasPermissions(level.get()));
    }

    @SubscribeEvent
    static void onGatherNodes(PermissionGatherEvent.Nodes event) {
        event.addNodes(STATS, LEADERBOARD, TPS, MAP, EVENT, CHALLENGE, TREASURE, RANK, SUMMARY, PLACE, GOAL, BOUNTY, HUNT, PARTICLES, NICK, NICK_COLORS, SEEN, ARENA, MENU, PROGRESS, ADMIN, LAG_ALERTS);
    }

    public static boolean has(ServerPlayer player, PermissionNode<Boolean> node) {
        Boolean byRole = Roles.decides(player, node.getNodeName());
        return byRole != null ? byRole : PermissionAPI.getPermission(player, node);
    }

    public static boolean has(CommandSourceStack source, PermissionNode<Boolean> node) {
        ServerPlayer player = source.getPlayer();
        // console, command blocks and functions
        return player != null ? has(player, node) : source.hasPermission(2);
    }
}
