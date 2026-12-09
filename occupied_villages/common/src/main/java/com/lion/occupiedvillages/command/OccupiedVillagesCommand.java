package com.lion.occupiedvillages.command;

import net.minecraft.command.permission.Permission;
import net.minecraft.command.permission.PermissionLevel;
import com.lion.occupiedvillages.config.OccupiedVillagesConfig;
import com.lion.occupiedvillages.village.VillageOccupier;
import com.lion.occupiedvillages.village.VillageRecord;
import com.lion.occupiedvillages.village.VillageState;
import com.lion.occupiedvillages.village.VillageStatus;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.StructureTags;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.structure.StructureStart;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.gen.structure.Structure;
import org.jetbrains.annotations.Nullable;

public final class OccupiedVillagesCommand {
    private OccupiedVillagesCommand() {}

    public static void register(CommandDispatcher<ServerCommandSource> dispatcher) {
        dispatcher.register(CommandManager.literal("occupiedvillages")
            .requires(source -> source.getPermissions().hasPermission(new Permission.Level(PermissionLevel.GAMEMASTERS)))
            .then(CommandManager.literal("occupy").executes(OccupiedVillagesCommand::occupy))
            .then(CommandManager.literal("status").executes(OccupiedVillagesCommand::status))
            .then(CommandManager.literal("liberate").executes(OccupiedVillagesCommand::liberate)));
    }

    private static int occupy(CommandContext<ServerCommandSource> context) {
        ServerCommandSource source = context.getSource();
        ServerWorld world = source.getWorld();
        StructureStart start = findVillage(world, source);

        if (start == null) {
            source.sendError(Text.literal("There is no village here."));
            return 0;
        }

        long key = start.getPos().toLong();
        VillageState state = VillageState.get(world);

        if (state.isKnown(key)) {
            source.sendError(Text.literal("This village is already occupied or liberated."));
            return 0;
        }

        if (!VillageState.boxLoaded(world, start.getBoundingBox())) {
            source.sendError(Text.literal("The village is not fully loaded yet."));
            return 0;
        }

        if (!VillageOccupier.occupy(world, state, key, start, OccupiedVillagesConfig.get())) {
            source.sendError(Text.literal("The village's bell area is not fully loaded yet."));
            return 0;
        }

        source.sendFeedback(() -> Text.literal("Village occupied."), true);
        return 1;
    }

    private static int liberate(CommandContext<ServerCommandSource> context) {
        ServerCommandSource source = context.getSource();
        ServerWorld world = source.getWorld();
        VillageState state = VillageState.get(world);
        Long key = state.knownKeyNear(BlockPos.ofFloored(source.getPosition()));
        VillageRecord record = key != null ? state.get(key) : null;

        if (record == null) {
            source.sendError(Text.literal("There is no occupied village here."));
            return 0;
        }

        if (record.status == VillageStatus.LIBERATED) {
            source.sendError(Text.literal("This village is already liberated."));
            return 0;
        }

        if (source.getEntity() instanceof ServerPlayerEntity player) {
            state.addContributor(key, player.getUuid());
        }

        state.liberateNow(world, key, record);
        source.sendFeedback(() -> Text.literal("Village liberated."), true);
        return 1;
    }

    private static int status(CommandContext<ServerCommandSource> context) {
        ServerCommandSource source = context.getSource();
        ServerWorld world = source.getWorld();
        VillageState state = VillageState.get(world);
        Long key = state.knownKeyNear(BlockPos.ofFloored(source.getPosition()));
        VillageRecord record = key != null ? state.get(key) : null;

        if (record == null) {
            source.sendFeedback(() -> Text.literal("This village is not occupied."), false);
            return 1;
        }

        source.sendFeedback(
                () -> Text.literal("Status: " + record.status + ", garrison " + record.garrison.size() + "/" + record.totalGarrisonSpawned
            + ", captives " + record.captives.size() + ", stash " + record.stash.size()),
                false
        );
        return 1;
    }

    /// The village whose outer bounds hold the player's column, at any height.
    @Nullable
    private static StructureStart findVillage(ServerWorld world, ServerCommandSource source) {
        BlockPos pos = BlockPos.ofFloored(source.getPosition());
        Registry<Structure> registry = world.getRegistryManager().getOrThrow(RegistryKeys.STRUCTURE);
        for (StructureStart start : world.getStructureAccessor().getStructureStarts(
                new ChunkPos(pos),
                structure -> registry.getEntry(structure).isIn(StructureTags.VILLAGE)
        )) {
            BlockBox box = start.getBoundingBox();

            if (pos.getX() >= box.getMinX() && pos.getX() <= box.getMaxX()
                && pos.getZ() >= box.getMinZ() && pos.getZ() <= box.getMaxZ()) {
                return start;
            }
        }
        return null;
    }
}
