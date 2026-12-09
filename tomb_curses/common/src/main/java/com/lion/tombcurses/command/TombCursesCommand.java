package com.lion.tombcurses.command;

import net.minecraft.command.permission.Permission;
import net.minecraft.command.permission.PermissionLevel;
import com.lion.tombcurses.curse.CurseManager;
import com.lion.tombcurses.curse.CurseRecord;
import com.lion.tombcurses.curse.CurseState;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.entity.Entity;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.structure.StructureStart;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.ChunkStatus;
import net.minecraft.world.gen.structure.Structure;
import net.minecraft.world.gen.structure.StructureKeys;
import org.jetbrains.annotations.Nullable;

public final class TombCursesCommand {
    private static final int SEARCH_RANGE = 64;

    private TombCursesCommand() {}

    public static void register(CommandDispatcher<ServerCommandSource> dispatcher) {
        dispatcher.register(CommandManager.literal("tombcurses")
                .requires(source -> source.getPermissions().hasPermission(new Permission.Level(PermissionLevel.GAMEMASTERS)))
                .then(CommandManager.literal("info").executes(TombCursesCommand::info))
                .then(CommandManager.literal("curse").executes(TombCursesCommand::curse))
                .then(CommandManager.literal("lift").executes(TombCursesCommand::lift)));
    }

    private static int info(CommandContext<ServerCommandSource> context) {
        ServerCommandSource source = context.getSource();
        ServerPlayerEntity player = source.getPlayer();
        ServerWorld overworld = player == null ? null : source.getServer().getOverworld();

        if (overworld == null) {
            source.sendError(Text.literal("Only a player can run this"));
            return 0;
        }

        CurseRecord record = CurseState.get(overworld).peek(player.getUuid());

        if (record == null) {
            source.sendFeedback(() -> Text.literal("Not cursed"), false);
            return 1;
        }

        Entity mummy = record.mummy == null ? null : overworld.getEntity(record.mummy);
        String status = mummy == null || !mummy.isAlive()
                ? "unloaded"
                : "alive, " + (int) mummy.distanceTo(player) + " blocks away";
        source.sendFeedback(
                () -> Text.literal("Mummy " + record.mummyName + ": " + status
                + " (temple key " + record.temple + ")"),
                false
        );
        return 1;
    }

    private static int curse(CommandContext<ServerCommandSource> context) {
        ServerCommandSource source = context.getSource();
        ServerPlayerEntity player = source.getPlayer();

        if (player == null) {
            source.sendError(Text.literal("Only a player can run this"));
            return 0;
        }

        ServerWorld world = source.getWorld();

        if (world.getRegistryKey() != World.OVERWORLD) {
            source.sendError(Text.literal("Curses only work in the overworld"));
            return 0;
        }

        StructureStart temple = findNearestTemple(world, player.getBlockPos());

        if (temple == null) {
            source.sendError(Text.literal("No desert temple within " + SEARCH_RANGE + " blocks"));
            return 0;
        }

        long templeKey = temple.getPos().toLong();

        if (CurseState.get(world).isLifted(templeKey)) {
            source.sendError(Text.literal("Temple curse already lifted."));
            return 0;
        }

        if (!CurseManager.curse(player, world, templeKey)) {
            source.sendError(Text.literal("Already cursed or no room for a mummy"));
            return 0;
        }

        source.sendFeedback(() -> Text.literal("Cursed"), false);
        return 1;
    }

    private static int lift(CommandContext<ServerCommandSource> context) {
        ServerCommandSource source = context.getSource();
        ServerPlayerEntity player = source.getPlayer();
        ServerWorld overworld = player == null ? null : source.getServer().getOverworld();

        if (overworld == null) {
            source.sendError(Text.literal("Only a player can run this"));
            return 0;
        }

        boolean lifted = CurseManager.lift(overworld, player.getUuid());
        source.sendFeedback(() -> Text.literal(lifted ? "Curse removed" : "Not cursed"), false);
        return lifted ? 1 : 0;
    }

    @Nullable
    private static StructureStart findNearestTemple(ServerWorld world, BlockPos origin) {
        Registry<Structure> structures = world.getRegistryManager().getOrThrow(RegistryKeys.STRUCTURE);
        Structure desertPyramid = structures.get(StructureKeys.DESERT_PYRAMID);

        if (desertPyramid == null) {
            return null;
        }

        ChunkPos center = new ChunkPos(origin);
        int chunkRadius = SEARCH_RANGE / 16 + 1;
        StructureStart nearest = null;
        double nearestDistance = (double) SEARCH_RANGE * SEARCH_RANGE;
        for (int dx = -chunkRadius; dx <= chunkRadius; dx++) {
            for (int dz = -chunkRadius; dz <= chunkRadius; dz++) {
                if (!world.isChunkLoaded(ChunkPos.toLong(center.x + dx, center.z + dz))) {
                    continue;
                }

                Chunk chunk = world.getChunk(center.x + dx, center.z + dz, ChunkStatus.FULL, false);

                if (chunk == null) {
                    continue;
                }

                LongSet references = chunk.getStructureReferences().get(desertPyramid);

                if (references == null) {
                    continue;
                }

                for (long startKey : references) {
                    StructureStart start = loadedStart(world, desertPyramid, startKey);

                    if (start == null) {
                        continue;
                    }

                    double distance = start.getBoundingBox().getCenter().getSquaredDistance(origin);

                    if (distance < nearestDistance) {
                        nearestDistance = distance;
                        nearest = start;
                    }
                }
            }
        }
        return nearest;
    }

    @Nullable
    private static StructureStart loadedStart(ServerWorld world, Structure structure, long startKey) {
        if (!world.isChunkLoaded(startKey)) {
            return null;
        }

        ChunkPos startPos = new ChunkPos(startKey);
        Chunk chunk = world.getChunk(startPos.x, startPos.z, ChunkStatus.FULL, false);

        if (chunk == null) {
            return null;
        }

        StructureStart start = chunk.getStructureStart(structure);
        return start != null && start.hasChildren() ? start : null;
    }
}
