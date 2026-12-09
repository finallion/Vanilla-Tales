package com.lion.occupiedvillages.command;

import com.lion.occupiedvillages.config.OccupiedVillagesConfig;
import com.lion.occupiedvillages.village.VillageOccupier;
import com.lion.occupiedvillages.village.VillageRecord;
import com.lion.occupiedvillages.village.VillageState;
import com.lion.occupiedvillages.village.VillageStatus;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permission;
import net.minecraft.server.permissions.PermissionLevel;
import net.minecraft.tags.StructureTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import org.jetbrains.annotations.Nullable;

public final class OccupiedVillagesCommand {
    private OccupiedVillagesCommand() {}

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("occupiedvillages")
            .requires(source -> source.permissions().hasPermission(new Permission.HasCommandLevel(PermissionLevel.GAMEMASTERS)))
            .then(Commands.literal("occupy").executes(OccupiedVillagesCommand::occupy))
            .then(Commands.literal("status").executes(OccupiedVillagesCommand::status))
            .then(Commands.literal("liberate").executes(OccupiedVillagesCommand::liberate)));
    }

    private static int occupy(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        ServerLevel world = source.getLevel();
        StructureStart start = findVillage(world, source);

        if (start == null) {
            source.sendFailure(Component.literal("There is no village here."));
            return 0;
        }

        long key = start.getChunkPos().pack();
        VillageState state = VillageState.get(world);

        if (state.isKnown(key)) {
            source.sendFailure(Component.literal("This village is already occupied or liberated."));
            return 0;
        }

        if (!VillageState.boxLoaded(world, start.getBoundingBox())) {
            source.sendFailure(Component.literal("The village is not fully loaded yet."));
            return 0;
        }

        if (!VillageOccupier.occupy(world, state, key, start, OccupiedVillagesConfig.get())) {
            source.sendFailure(Component.literal("The village's bell area is not fully loaded yet."));
            return 0;
        }

        source.sendSuccess(() -> Component.literal("Village occupied."), true);
        return 1;
    }

    private static int liberate(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        ServerLevel world = source.getLevel();
        VillageState state = VillageState.get(world);
        Long key = state.knownKeyNear(BlockPos.containing(source.getPosition()));
        VillageRecord record = key != null ? state.get(key) : null;

        if (record == null) {
            source.sendFailure(Component.literal("There is no occupied village here."));
            return 0;
        }

        if (record.status == VillageStatus.LIBERATED) {
            source.sendFailure(Component.literal("This village is already liberated."));
            return 0;
        }

        if (source.getEntity() instanceof ServerPlayer player) {
            state.addContributor(key, player.getUUID());
        }

        state.liberateNow(world, key, record);
        source.sendSuccess(() -> Component.literal("Village liberated."), true);
        return 1;
    }

    private static int status(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        ServerLevel world = source.getLevel();
        VillageState state = VillageState.get(world);
        Long key = state.knownKeyNear(BlockPos.containing(source.getPosition()));
        VillageRecord record = key != null ? state.get(key) : null;

        if (record == null) {
            source.sendSuccess(() -> Component.literal("This village is not occupied."), false);
            return 1;
        }

        source.sendSuccess(
                () -> Component.literal("Status: " + record.status + ", garrison " + record.garrison.size() + "/" + record.totalGarrisonSpawned
            + ", captives " + record.captives.size() + ", stash " + record.stash.size()),
                false
        );
        return 1;
    }

    /// The village whose outer bounds hold the player's column, at any height.
    @Nullable
    private static StructureStart findVillage(ServerLevel world, CommandSourceStack source) {
        BlockPos pos = BlockPos.containing(source.getPosition());
        Registry<Structure> registry = world.registryAccess().lookupOrThrow(Registries.STRUCTURE);
        for (StructureStart start : world.structureManager().startsForStructure(
                SectionPos.blockToSectionCoord(pos.getX()),
                SectionPos.blockToSectionCoord(pos.getZ()),
                structure -> registry.wrapAsHolder(structure).is(StructureTags.VILLAGE)
        )) {
            BoundingBox box = start.getBoundingBox();

            if (pos.getX() >= box.minX() && pos.getX() <= box.maxX()
                && pos.getZ() >= box.minZ() && pos.getZ() <= box.maxZ()) {
                return start;
            }
        }
        return null;
    }
}
