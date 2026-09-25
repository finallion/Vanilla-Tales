package com.lion.occupiedvillages.command;

import com.lion.occupiedvillages.config.OccupiedVillagesConfig;
import com.lion.occupiedvillages.village.VillageOccupier;
import com.lion.occupiedvillages.village.VillageRecord;
import com.lion.occupiedvillages.village.VillageState;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.registry.tag.StructureTags;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.structure.StructureStart;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;

public final class OccupiedVillagesCommand {
    private OccupiedVillagesCommand() {}

    public static void register(CommandDispatcher<ServerCommandSource> dispatcher) {
        dispatcher.register(CommandManager.literal("occupiedvillages")
            .requires(source -> source.hasPermissionLevel(2))
            .then(CommandManager.literal("occupy").executes(OccupiedVillagesCommand::occupy))
            .then(CommandManager.literal("status").executes(OccupiedVillagesCommand::status)));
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

        VillageOccupier.occupy(world, state, key, start, OccupiedVillagesConfig.get());
        source.sendFeedback(() -> Text.literal("Village occupied."), true);
        return 1;
    }

    private static int status(CommandContext<ServerCommandSource> context) {
        ServerCommandSource source = context.getSource();
        ServerWorld world = source.getWorld();
        StructureStart start = findVillage(world, source);
        if (start == null) {
            source.sendError(Text.literal("There is no village here."));
            return 0;
        }

        VillageRecord record = VillageState.get(world).get(start.getPos().toLong());
        if (record == null) {
            source.sendFeedback(() -> Text.literal("This village is not occupied."), false);
            return 1;
        }

        source.sendFeedback(() -> Text.literal("Status: " + record.status + ", garrison " + record.garrison.size() + "/" + record.totalGarrisonSpawned
            + ", captives " + record.captives.size() + ", stash " + record.stash.size()), false);
        return 1;
    }

    private static StructureStart findVillage(ServerWorld world, ServerCommandSource source) {
        BlockPos pos = BlockPos.ofFloored(source.getPosition());
        StructureStart start = world.getStructureAccessor().getStructureContaining(pos, StructureTags.VILLAGE);
        return start == StructureStart.DEFAULT ? null : start;
    }
}
