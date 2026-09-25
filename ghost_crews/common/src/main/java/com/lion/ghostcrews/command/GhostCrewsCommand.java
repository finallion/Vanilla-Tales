package com.lion.ghostcrews.command;

import com.lion.ghostcrews.config.GhostCrewsConfig;
import com.lion.ghostcrews.wreck.CrewMember;
import com.lion.ghostcrews.wreck.WreckIdentity;
import com.lion.ghostcrews.wreck.WreckManager;
import com.lion.ghostcrews.wreck.WreckNaming;
import com.lion.ghostcrews.wreck.WreckRecord;
import com.lion.ghostcrews.wreck.WreckState;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.entity.Entity;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.structure.StructureStart;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;

public final class GhostCrewsCommand {
    private static final double SEARCH_RANGE = 64.0;

    private GhostCrewsCommand() {}

    public static void register(CommandDispatcher<ServerCommandSource> dispatcher) {
        dispatcher.register(CommandManager.literal("ghostcrews")
                .requires(source -> source.hasPermissionLevel(2))
                .then(CommandManager.literal("info").executes(GhostCrewsCommand::info)));
    }

    private static int info(CommandContext<ServerCommandSource> context) {
        ServerCommandSource source = context.getSource();
        ServerPlayerEntity player = source.getPlayer();
        if (player == null) {
            source.sendError(Text.literal("Only a player can run this"));
            return 0;
        }
        ServerWorld world = source.getWorld();
        StructureStart nearest = WreckManager.findNearestWreck(world, player.getPos(), SEARCH_RANGE);
        if (nearest == null) {
            source.sendError(Text.literal("No wreck within " + (int) SEARCH_RANGE + " blocks"));
            return 0;
        }
        long key = ChunkPos.toLong(nearest.getPos().x, nearest.getPos().z);
        WreckRecord record = WreckState.get(world).record(key);
        WreckIdentity identity = WreckNaming.generate(world.getSeed(), key);

        source.sendFeedback(() -> Text.literal(identity.shipName() + "  (key " + key + ")"), false);
        source.sendFeedback(() -> Text.literal("pacified: " + record.pacified + ", log dropped: " + record.logDropped), false);
        reportChests(source, world, record);
        for (CrewMember member : record.crew) {
            reportMember(source, world, identity, record, member);
        }
        return 1;
    }

    private static void reportChests(ServerCommandSource source, ServerWorld world, WreckRecord record) {
        int total = record.chestPositions.size();
        int full = 0;
        for (long pos : record.chestPositions) {
            if (WreckManager.isContainerFull(world, BlockPos.fromLong(pos))) full++;
        }
        int finalFull = full;
        source.sendFeedback(() -> Text.literal("chests: " + finalFull + "/" + total + " full"), false);
    }

    private static void reportMember(ServerCommandSource source, ServerWorld world, WreckIdentity identity,
                                      WreckRecord record, CrewMember member) {
        String role = member.index == 0 ? "captain" : member.index == 1 ? "helmsman" : "sailor";
        String name = member.index == 0 ? "Captain " + identity.captainSurname() : identity.crewName(member.index);
        Entity entity = member.entityUuid != null ? world.getEntity(member.entityUuid) : null;
        String status;
        if (entity != null) {
            status = "alive";
        } else if (record.pacified) {
            status = "gone";
        } else {
            long remainingTicks = GhostCrewsConfig.get().respawnCooldownTicks - (world.getTime() - member.lastDeathTick);
            status = remainingTicks <= 0 ? "respawning soon" : "respawn in " + (remainingTicks / 20) + "s";
        }
        String line = role + " " + name + ": " + status;
        source.sendFeedback(() -> Text.literal(line), false);
    }
}
