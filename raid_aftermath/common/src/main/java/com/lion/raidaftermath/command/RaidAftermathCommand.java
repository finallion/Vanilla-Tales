package com.lion.raidaftermath.command;

import com.lion.raidaftermath.state.DamageRecord;
import com.lion.raidaftermath.state.RaidAftermathState;
import com.lion.raidaftermath.village.VillageLookup;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permission;
import net.minecraft.server.permissions.PermissionLevel;
import net.minecraft.world.level.levelgen.structure.StructureStart;

import java.util.List;
import java.util.Optional;

public final class RaidAftermathCommand {
    private RaidAftermathCommand() {}

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("raidaftermath")
            .requires(source -> source.permissions().hasPermission(new Permission.HasCommandLevel(PermissionLevel.GAMEMASTERS)))
            .then(Commands.literal("status").executes(RaidAftermathCommand::status)));
    }

    private static int status(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();

        if (!(source.getEntity() instanceof ServerPlayer player)) {
            source.sendFailure(Component.literal("Only a player can run this command."));
            return 0;
        }

        ServerLevel world = source.getLevel();
        Optional<StructureStart> start = VillageLookup.findStartAround(world, player.blockPosition());

        if (start.isEmpty()) {
            source.sendSuccess(() -> Component.literal("No village here."), false);
            return 0;
        }

        long villageKey = VillageLookup.villageKey(start.get());
        RaidAftermathState state = RaidAftermathState.get(world);
        List<DamageRecord> records = state.openRecordsFor(villageKey);
        int houses = state.houseCountFor(villageKey);
        source.sendSuccess(() -> Component.literal(records.size() + " open positions, " + houses + " houses"), false);

        int shown = Math.min(10, records.size());
        for (int i = 0; i < shown; i++) {
            DamageRecord record = records.get(i);
            BlockPos pos = BlockPos.of(record.pos);
            String blockId = BuiltInRegistries.BLOCK.getKey(record.state.getBlock()).toString();
            source.sendSuccess(() -> Component.literal(pos.toShortString() + ": " + blockId), false);
        }
        return records.size();
    }
}
