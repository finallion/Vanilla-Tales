package com.lion.hermithuts.command;

import com.lion.hermithuts.structure.HermitHutPiece;
import com.lion.hermithuts.structure.HermitHutStructures;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.datafixers.util.Pair;
import java.util.Comparator;
import java.util.Optional;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.permissions.Permission;
import net.minecraft.server.permissions.PermissionLevel;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.phys.AABB;

public final class HermitHutsCommand {
    private static final int LOCATE_RADIUS_CHUNKS = 100;
    private static final double INFO_RANGE = 32.0;

    private HermitHutsCommand() {}

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("hermithuts")
                .requires(source -> source.permissions().hasPermission(new Permission.HasCommandLevel(PermissionLevel.GAMEMASTERS)))
                .then(Commands.literal("locate").executes(HermitHutsCommand::locate))
                .then(Commands.literal("info").executes(HermitHutsCommand::info)));
    }

    private static int locate(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        ServerLevel world = source.getLevel();
        ResourceKey<Structure> key = ResourceKey.create(Registries.STRUCTURE, HermitHutStructures.STRUCTURE_ID);
        Optional<Holder.Reference<Structure>> entry = world.registryAccess().lookupOrThrow(Registries.STRUCTURE).get(key);

        if (entry.isEmpty()) {
            source.sendFailure(Component.literal("The hermit hut structure is not loaded"));
            return 0;
        }

        Pair<BlockPos, Holder<Structure>> found = world.getChunkSource().getGenerator()
                .findNearestMapStructure(
                        world,
                        HolderSet.direct(entry.get()),
                        BlockPos.containing(source.getPosition()),
                        LOCATE_RADIUS_CHUNKS,
                        false
                );

        if (found == null) {
            source.sendFailure(Component.literal("No hermit hut within " + LOCATE_RADIUS_CHUNKS + " chunks"));
            return 0;
        }

        BlockPos pos = found.getFirst();
        source.sendSuccess(() -> Component.literal("Nearest hermit hut at " + pos.getX() + " " + pos.getZ()), false);
        return 1;
    }

    private static int info(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        ServerLevel world = source.getLevel();
        AABB area = new AABB(BlockPos.containing(source.getPosition())).inflate(INFO_RANGE);
        Optional<Villager> nearest = world
                .getEntitiesOfClass(Villager.class, area, villager -> villager.entityTags().contains(HermitHutPiece.HERMIT_TAG))
                .stream()
                .min(Comparator.comparingDouble(villager -> villager.distanceToSqr(source.getPosition())));

        if (nearest.isEmpty()) {
            source.sendFailure(Component.literal("No hermit within " + (int) INFO_RANGE + " blocks"));
            return 0;
        }

        Villager hermit = nearest.get();
        String name = hermit.hasCustomName() ? hermit.getCustomName().getString() : "unnamed";
        String line = name + ": " + hermit.getVillagerData().profession().unwrapKey().map(k -> k.identifier().getPath()).orElse("unknown") + ", level "
                + hermit.getVillagerData().level() + ", " + hermit.getOffers().size() + " offers";
        source.sendSuccess(() -> Component.literal(line), false);
        return 1;
    }
}
