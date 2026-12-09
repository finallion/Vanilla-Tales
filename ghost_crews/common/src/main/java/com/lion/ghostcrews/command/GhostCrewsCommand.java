package com.lion.ghostcrews.command;

import net.minecraft.command.permission.Permission;
import net.minecraft.command.permission.PermissionLevel;
import com.lion.ghostcrews.config.GhostCrewsConfig;
import com.lion.ghostcrews.wreck.CrewMember;
import com.lion.ghostcrews.wreck.WreckIdentity;
import com.lion.ghostcrews.wreck.WreckManager;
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
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;

public final class GhostCrewsCommand {
    private static final double SEARCH_RANGE = 64.0;
    private static final String RULE = "----------------";

    private GhostCrewsCommand() {}

    public static void register(CommandDispatcher<ServerCommandSource> dispatcher) {
        dispatcher.register(CommandManager.literal("ghostcrews")
                .requires(source -> source.getPermissions().hasPermission(new Permission.Level(PermissionLevel.GAMEMASTERS)))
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
        StructureStart nearest = WreckManager.findNearestWreck(world, player.getEntityPos(), SEARCH_RANGE);

        if (nearest == null) {
            source.sendError(Text.literal("No wreck within " + (int) SEARCH_RANGE + " blocks"));
            return 0;
        }

        long key = ChunkPos.toLong(nearest.getPos().x, nearest.getPos().z);
        WreckState state = WreckState.get(world);
        WreckRecord record = state.record(key);
        WreckIdentity identity = WreckManager.identity(world, state, key);

        rule(source);
        source.sendFeedback(
                () -> Text.literal(identity.shipName()).formatted(Formatting.GOLD)
                .append(Text.literal("  ghost crew, key " + key).formatted(Formatting.GRAY)),
                false
        );
        rule(source);
        label(
                source,
                "state",
                record.pacified ? "pacified" : "active",
                record.pacified ? Formatting.GREEN : Formatting.YELLOW
        );
        label(source, "log dropped", String.valueOf(record.logDropped), Formatting.GRAY);
        reportChests(source, world, record);
        for (CrewMember member : record.crew) {
            reportMember(source, world, identity, record, member);
        }
        return 1;
    }

    private static void rule(ServerCommandSource source) {
        source.sendFeedback(() -> Text.literal(RULE).formatted(Formatting.DARK_GRAY), false);
    }

    private static void label(ServerCommandSource source, String label, String value, Formatting colour) {
        source.sendFeedback(
                () -> Text.literal(label + ": ").formatted(Formatting.DARK_AQUA)
                .append(Text.literal(value).formatted(colour)),
                false
        );
    }

    private static void reportChests(ServerCommandSource source, ServerWorld world, WreckRecord record) {
        int total = record.chestPositions.size();
        int full = 0;
        for (long pos : record.chestPositions) {
            if (WreckManager.isContainerFull(world, BlockPos.fromLong(pos))) {
                full++;
            }
        }
        int finalFull = full;
        label(source, "chests", finalFull + "/" + total + " full", finalFull == 0 ? Formatting.GREEN : Formatting.GRAY);
    }

    private static void reportMember(
            ServerCommandSource source,
            ServerWorld world,
            WreckIdentity identity,
            WreckRecord record,
            CrewMember member
    ) {
        String role = member.index == 0 ? "captain" : member.index == 1 ? "helmsman" : "sailor";
        String name = member.index == 0 ? "Captain " + identity.captainSurname() : identity.crewName(member.index);
        Entity entity = member.entityUuid != null ? world.getEntity(member.entityUuid) : null;
        String status;
        Formatting colour;

        if (entity != null) {
            status = "alive";
            colour = Formatting.GREEN;
        } else if (record.pacified) {
            status = "gone";
            colour = Formatting.GRAY;
        } else {
            long remainingTicks = GhostCrewsConfig.get().respawnCooldownTicks - (world.getTime() - member.lastDeathTick);
            status = remainingTicks <= 0 ? "respawning soon" : "respawn in " + (remainingTicks / 20) + "s";
            colour = Formatting.YELLOW;
        }

        label(source, role + " " + name, status, colour);
    }
}
