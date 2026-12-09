package com.lion.hermithuts.command;

import net.minecraft.command.permission.Permission;
import net.minecraft.command.permission.PermissionLevel;
import com.lion.hermithuts.structure.HermitHutPiece;
import com.lion.hermithuts.structure.HermitHutStructures;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.datafixers.util.Pair;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.entry.RegistryEntryList;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.world.gen.structure.Structure;

import java.util.Comparator;
import java.util.Optional;

public final class HermitHutsCommand {
    private static final int LOCATE_RADIUS_CHUNKS = 100;
    private static final double INFO_RANGE = 32.0;

    private HermitHutsCommand() {}

    public static void register(CommandDispatcher<ServerCommandSource> dispatcher) {
        dispatcher.register(CommandManager.literal("hermithuts")
                .requires(source -> source.getPermissions().hasPermission(new Permission.Level(PermissionLevel.GAMEMASTERS)))
                .then(CommandManager.literal("locate").executes(HermitHutsCommand::locate))
                .then(CommandManager.literal("info").executes(HermitHutsCommand::info)));
    }

    private static int locate(CommandContext<ServerCommandSource> context) {
        ServerCommandSource source = context.getSource();
        ServerWorld world = source.getWorld();
        RegistryKey<Structure> key = RegistryKey.of(RegistryKeys.STRUCTURE, HermitHutStructures.STRUCTURE_ID);
        Optional<RegistryEntry.Reference<Structure>> entry = world.getRegistryManager().getOrThrow(RegistryKeys.STRUCTURE).getOptional(key);

        if (entry.isEmpty()) {
            source.sendError(Text.literal("The hermit hut structure is not loaded"));
            return 0;
        }

        Pair<BlockPos, RegistryEntry<Structure>> found = world.getChunkManager().getChunkGenerator()
                .locateStructure(
                        world,
                        RegistryEntryList.of(entry.get()),
                        BlockPos.ofFloored(source.getPosition()),
                        LOCATE_RADIUS_CHUNKS,
                        false
                );

        if (found == null) {
            source.sendError(Text.literal("No hermit hut within " + LOCATE_RADIUS_CHUNKS + " chunks"));
            return 0;
        }

        BlockPos pos = found.getFirst();
        source.sendFeedback(() -> Text.literal("Nearest hermit hut at " + pos.getX() + " " + pos.getZ()), false);
        return 1;
    }

    private static int info(CommandContext<ServerCommandSource> context) {
        ServerCommandSource source = context.getSource();
        ServerWorld world = source.getWorld();
        Box area = new Box(BlockPos.ofFloored(source.getPosition())).expand(INFO_RANGE);
        Optional<VillagerEntity> nearest = world
                .getEntitiesByClass(VillagerEntity.class, area, villager -> villager.getCommandTags().contains(HermitHutPiece.HERMIT_TAG))
                .stream()
                .min(Comparator.comparingDouble(villager -> villager.squaredDistanceTo(source.getPosition())));

        if (nearest.isEmpty()) {
            source.sendError(Text.literal("No hermit within " + (int) INFO_RANGE + " blocks"));
            return 0;
        }

        VillagerEntity hermit = nearest.get();
        String name = hermit.hasCustomName() ? hermit.getCustomName().getString() : "unnamed";
        String line = name + ": " + hermit.getVillagerData().profession().getKey().map(k -> k.getValue().getPath()).orElse("unknown") + ", level "
                + hermit.getVillagerData().level() + ", " + hermit.getOffers().size() + " offers";
        source.sendFeedback(() -> Text.literal(line), false);
        return 1;
    }
}
