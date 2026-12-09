package com.lion.tombcurses.command;

import com.lion.tombcurses.curse.CurseManager;
import com.lion.tombcurses.curse.CurseRecord;
import com.lion.tombcurses.curse.CurseState;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permission;
import net.minecraft.server.permissions.PermissionLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.BuiltinStructures;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import org.jetbrains.annotations.Nullable;

public final class TombCursesCommand {
    private static final int SEARCH_RANGE = 64;

    private TombCursesCommand() {}

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("tombcurses")
                .requires(source -> source.permissions().hasPermission(new Permission.HasCommandLevel(PermissionLevel.GAMEMASTERS)))
                .then(Commands.literal("info").executes(TombCursesCommand::info))
                .then(Commands.literal("curse").executes(TombCursesCommand::curse))
                .then(Commands.literal("lift").executes(TombCursesCommand::lift)));
    }

    private static int info(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        ServerPlayer player = source.getPlayer();
        ServerLevel overworld = player == null ? null : source.getServer().overworld();

        if (overworld == null) {
            source.sendFailure(Component.literal("Only a player can run this"));
            return 0;
        }

        CurseRecord record = CurseState.get(overworld).peek(player.getUUID());

        if (record == null) {
            source.sendSuccess(() -> Component.literal("Not cursed"), false);
            return 1;
        }

        Entity mummy = record.mummy == null ? null : overworld.getEntity(record.mummy);
        String status = mummy == null || !mummy.isAlive()
                ? "unloaded"
                : "alive, " + (int) mummy.distanceTo(player) + " blocks away";
        source.sendSuccess(
                () -> Component.literal("Mummy " + record.mummyName + ": " + status
                + " (temple key " + record.temple + ")"),
                false
        );
        return 1;
    }

    private static int curse(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        ServerPlayer player = source.getPlayer();

        if (player == null) {
            source.sendFailure(Component.literal("Only a player can run this"));
            return 0;
        }

        ServerLevel world = source.getLevel();

        if (world.dimension() != Level.OVERWORLD) {
            source.sendFailure(Component.literal("Curses only work in the overworld"));
            return 0;
        }

        StructureStart temple = findNearestTemple(world, player.blockPosition());

        if (temple == null) {
            source.sendFailure(Component.literal("No desert temple within " + SEARCH_RANGE + " blocks"));
            return 0;
        }

        long templeKey = temple.getChunkPos().pack();

        if (CurseState.get(world).isLifted(templeKey)) {
            source.sendFailure(Component.literal("Temple curse already lifted."));
            return 0;
        }

        if (!CurseManager.curse(player, world, templeKey)) {
            source.sendFailure(Component.literal("Already cursed or no room for a mummy"));
            return 0;
        }

        source.sendSuccess(() -> Component.literal("Cursed"), false);
        return 1;
    }

    private static int lift(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        ServerPlayer player = source.getPlayer();
        ServerLevel overworld = player == null ? null : source.getServer().overworld();

        if (overworld == null) {
            source.sendFailure(Component.literal("Only a player can run this"));
            return 0;
        }

        boolean lifted = CurseManager.lift(overworld, player.getUUID());
        source.sendSuccess(() -> Component.literal(lifted ? "Curse removed" : "Not cursed"), false);
        return lifted ? 1 : 0;
    }

    @Nullable
    private static StructureStart findNearestTemple(ServerLevel world, BlockPos origin) {
        Registry<Structure> structures = world.registryAccess().lookupOrThrow(Registries.STRUCTURE);
        Structure desertPyramid = structures.getValue(BuiltinStructures.DESERT_PYRAMID);

        if (desertPyramid == null) {
            return null;
        }

        ChunkPos center = ChunkPos.containing(origin);
        int chunkRadius = SEARCH_RANGE / 16 + 1;
        StructureStart nearest = null;
        double nearestDistance = (double) SEARCH_RANGE * SEARCH_RANGE;
        for (int dx = -chunkRadius; dx <= chunkRadius; dx++) {
            for (int dz = -chunkRadius; dz <= chunkRadius; dz++) {
                if (!world.areEntitiesLoaded(ChunkPos.pack(center.x() + dx, center.z() + dz))) {
                    continue;
                }

                ChunkAccess chunk = world.getChunk(center.x() + dx, center.z() + dz, ChunkStatus.FULL, false);

                if (chunk == null) {
                    continue;
                }

                LongSet references = chunk.getAllReferences().get(desertPyramid);

                if (references == null) {
                    continue;
                }

                for (long startKey : references) {
                    StructureStart start = loadedStart(world, desertPyramid, startKey);

                    if (start == null) {
                        continue;
                    }

                    double distance = start.getBoundingBox().getCenter().distSqr(origin);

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
    private static StructureStart loadedStart(ServerLevel world, Structure structure, long startKey) {
        if (!world.areEntitiesLoaded(startKey)) {
            return null;
        }

        ChunkPos startPos = ChunkPos.unpack(startKey);
        ChunkAccess chunk = world.getChunk(startPos.x(), startPos.z(), ChunkStatus.FULL, false);

        if (chunk == null) {
            return null;
        }

        StructureStart start = chunk.getStartForStructure(structure);
        return start != null && start.isValid() ? start : null;
    }
}
