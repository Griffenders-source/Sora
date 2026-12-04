package com.griffenders.sora.board;

import com.griffenders.sora.Sora;
import com.griffenders.sora.config.SoraConfig;
import com.griffenders.sora.stats.Ranking;
import com.griffenders.sora.text.Lang;
import com.griffenders.sora.text.Texts;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Leaderboards floating in the world, drawn with vanilla text displays so players need
 * nothing installed. The entities are saved with their chunk like any other; we only keep
 * track of them to update the text.
 */
@EventBusSubscriber(modid = Sora.MOD_ID)
public final class Leaderboards {
    private static final String TAG = "sora_board";
    private static final double HEIGHT_ABOVE_PLAYER = 1.5;
    private static final int LINE_WIDTH = 250;
    private static final int BACKGROUND = 0x60000000;

    private Leaderboards() {
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % (SoraConfig.BOARDS_UPDATE_SECONDS.get() * 20) != 0 || !SoraConfig.BOARDS_ENABLED.get()) {
            return;
        }
        try {
            updateAll(server);
        } catch (RuntimeException e) {
            Sora.LOGGER.error("Sora boards", e);
        }
    }

    static void updateAll(MinecraftServer server) {
        BoardsData data = BoardsData.get(server);
        for (BoardsData.Board board : data.boards) {
            ServerLevel level = level(server, board.dimension);
            // entities load a little after their chunk: wait for them, or the board would be spawned twice
            if (level == null || !level.areEntitiesLoaded(ChunkPos.asLong(BlockPos.containing(board.pos)))) {
                continue;
            }
            Component text = text(server, board);
            if (level.getEntity(board.entity) instanceof Display.TextDisplay display) {
                display.setText(text);
            } else {
                Display.TextDisplay display = display(level, board.pos, text);
                board.entity = display.getUUID();
                data.setDirty();
                level.addFreshEntity(display);
            }
        }
    }

    @Nullable
    private static ServerLevel level(MinecraftServer server, String dimension) {
        ResourceLocation id = ResourceLocation.tryParse(dimension);
        return id == null ? null : server.getLevel(ResourceKey.create(Registries.DIMENSION, id));
    }

    /** Not added to the level yet: the board must know the entity first, see onEntityJoin. */
    private static Display.TextDisplay display(ServerLevel level, Vec3 pos, Component text) {
        Display.TextDisplay display = EntityType.TEXT_DISPLAY.create(level);
        display.moveTo(pos.x, pos.y, pos.z, 0, 0);
        display.setBillboardConstraints(Display.BillboardConstraints.CENTER);
        display.setLineWidth(LINE_WIDTH);
        display.setBackgroundColor(BACKGROUND);
        display.setText(text);
        display.addTag(TAG);
        return display;
    }

    private static Component text(MinecraftServer server, BoardsData.Board board) {
        // everyone sees the same text, so the server language
        String lang = Lang.server();
        Ranking ranking = Ranking.byId(board.ranking).orElse(Ranking.PLAYTIME);
        MutableComponent text = Texts.tr(lang, "sora.board.title", "criterion", Lang.get(lang, ranking.key())).copy();
        List<Ranking.Line> top = ranking.top(server, SoraConfig.BOARDS_SIZE.get());
        if (top.isEmpty()) {
            text.append("\n").append(Texts.tr(lang, "sora.leaderboard.empty"));
        }
        for (int i = 0; i < top.size(); i++) {
            Ranking.Line line = top.get(i);
            text.append("\n").append(Texts.tr(lang, "sora.board.line",
                    "rank_color", Ranking.rankColor(i),
                    "rank", i + 1,
                    "player", line.name(),
                    "value", ranking.format(lang, line.value())));
        }
        return text;
    }

    public static void create(ServerPlayer player, Ranking ranking) {
        ServerLevel level = player.serverLevel();
        Vec3 pos = player.position().add(0, HEIGHT_ABOVE_PLAYER, 0);
        BoardsData data = BoardsData.get(player.server);
        BoardsData.Board board = new BoardsData.Board(level.dimension().location().toString(), pos, ranking.id, new UUID(0, 0));
        Display.TextDisplay display = display(level, pos, text(player.server, board));
        board.entity = display.getUUID();
        data.boards.add(board);
        data.setDirty();
        level.addFreshEntity(display);
    }

    /** Removes the closest board within a few blocks. */
    public static boolean removeNear(ServerPlayer player, double radius) {
        BoardsData data = BoardsData.get(player.server);
        String dimension = player.level().dimension().location().toString();
        Optional<BoardsData.Board> closest = data.boards.stream()
                .filter(b -> b.dimension.equals(dimension) && b.pos.distanceTo(player.position()) <= radius)
                .min(Comparator.comparingDouble(b -> b.pos.distanceTo(player.position())));
        if (closest.isEmpty()) {
            return false;
        }
        Entity entity = player.serverLevel().getEntity(closest.get().entity);
        if (entity != null) {
            entity.discard();
        }
        data.boards.remove(closest.get());
        data.setDirty();
        return true;
    }

    public static List<String> describe(MinecraftServer server) {
        return BoardsData.get(server).boards.stream()
                .map(b -> b.ranking + " @ " + BlockPos.containing(b.pos).toShortString() + " (" + b.dimension + ")")
                .toList();
    }

    /** A board removed while its chunk was unloaded comes back with the chunk: drop it then. */
    @SubscribeEvent
    static void onEntityJoin(EntityJoinLevelEvent event) {
        Level level = event.getLevel();
        Entity entity = event.getEntity();
        if (!level.isClientSide() && entity.getTags().contains(TAG) && !BoardsData.get(level.getServer()).isBoard(entity.getUUID())) {
            event.setCanceled(true);
        }
    }
}
