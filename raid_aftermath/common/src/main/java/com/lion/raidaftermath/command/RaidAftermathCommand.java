package com.lion.raidaftermath.command;

import com.lion.raidaftermath.state.DamageRecord;
import com.lion.raidaftermath.state.RaidAftermathState;
import com.lion.raidaftermath.village.VillageLookup;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.command.permission.Permission;
import net.minecraft.command.permission.PermissionLevel;
import net.minecraft.registry.Registries;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.structure.StructureStart;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;

import java.util.List;
import java.util.Optional;

public final class RaidAftermathCommand {
    private RaidAftermathCommand() {}

    public static void register(CommandDispatcher<ServerCommandSource> dispatcher) {
        dispatcher.register(CommandManager.literal("raidaftermath")
            .requires(source -> source.getPermissions().hasPermission(new Permission.Level(PermissionLevel.GAMEMASTERS)))
            .then(CommandManager.literal("status").executes(RaidAftermathCommand::status)));
    }

    private static int status(CommandContext<ServerCommandSource> context) {
        ServerCommandSource source = context.getSource();

        if (!(source.getEntity() instanceof ServerPlayerEntity player)) {
            source.sendError(Text.literal("Only a player can run this command."));
            return 0;
        }

        ServerWorld world = source.getWorld();
        Optional<StructureStart> start = VillageLookup.findStartAround(world, player.getBlockPos());

        if (start.isEmpty()) {
            source.sendFeedback(() -> Text.literal("No village here."), false);
            return 0;
        }

        long villageKey = VillageLookup.villageKey(start.get());
        RaidAftermathState state = RaidAftermathState.get(world);
        List<DamageRecord> records = state.openRecordsFor(villageKey);
        int houses = state.houseCountFor(villageKey);
        source.sendFeedback(() -> Text.literal(records.size() + " open positions, " + houses + " houses"), false);

        int shown = Math.min(10, records.size());
        for (int i = 0; i < shown; i++) {
            DamageRecord record = records.get(i);
            BlockPos pos = BlockPos.fromLong(record.pos);
            String blockId = Registries.BLOCK.getId(record.state.getBlock()).toString();
            source.sendFeedback(() -> Text.literal(pos.toShortString() + ": " + blockId), false);
        }
        return records.size();
    }
}
