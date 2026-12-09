package com.lion.ghostcrews.command;

import com.lion.ghostcrews.config.GhostCrewsConfig;
import com.lion.ghostcrews.wreck.CrewMember;
import com.lion.ghostcrews.wreck.WreckIdentity;
import com.lion.ghostcrews.wreck.WreckManager;
import com.lion.ghostcrews.wreck.WreckRecord;
import com.lion.ghostcrews.wreck.WreckState;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permission;
import net.minecraft.server.permissions.PermissionLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.StructureStart;

public final class GhostCrewsCommand {
    private static final double SEARCH_RANGE = 64.0;
    private static final String RULE = "----------------";

    private GhostCrewsCommand() {}

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("ghostcrews")
                .requires(source -> source.permissions().hasPermission(new Permission.HasCommandLevel(PermissionLevel.GAMEMASTERS)))
                .then(Commands.literal("info").executes(GhostCrewsCommand::info)));
    }

    private static int info(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        ServerPlayer player = source.getPlayer();

        if (player == null) {
            source.sendFailure(Component.literal("Only a player can run this"));
            return 0;
        }

        ServerLevel world = source.getLevel();
        StructureStart nearest = WreckManager.findNearestWreck(world, player.position(), SEARCH_RANGE);

        if (nearest == null) {
            source.sendFailure(Component.literal("No wreck within " + (int) SEARCH_RANGE + " blocks"));
            return 0;
        }

        long key = ChunkPos.pack(nearest.getChunkPos().x(), nearest.getChunkPos().z());
        WreckState state = WreckState.get(world);
        WreckRecord record = state.record(key);
        WreckIdentity identity = WreckManager.identity(world, state, key);

        rule(source);
        source.sendSuccess(
                () -> Component.literal(identity.shipName()).withStyle(ChatFormatting.GOLD)
                .append(Component.literal("  ghost crew, key " + key).withStyle(ChatFormatting.GRAY)),
                false
        );
        rule(source);
        label(
                source,
                "state",
                record.pacified ? "pacified" : "active",
                record.pacified ? ChatFormatting.GREEN : ChatFormatting.YELLOW
        );
        label(source, "log dropped", String.valueOf(record.logDropped), ChatFormatting.GRAY);
        reportChests(source, world, record);
        for (CrewMember member : record.crew) {
            reportMember(source, world, identity, record, member);
        }
        return 1;
    }

    private static void rule(CommandSourceStack source) {
        source.sendSuccess(() -> Component.literal(RULE).withStyle(ChatFormatting.DARK_GRAY), false);
    }

    private static void label(CommandSourceStack source, String label, String value, ChatFormatting colour) {
        source.sendSuccess(
                () -> Component.literal(label + ": ").withStyle(ChatFormatting.DARK_AQUA)
                .append(Component.literal(value).withStyle(colour)),
                false
        );
    }

    private static void reportChests(CommandSourceStack source, ServerLevel world, WreckRecord record) {
        int total = record.chestPositions.size();
        int full = 0;
        for (long pos : record.chestPositions) {
            if (WreckManager.isContainerFull(world, BlockPos.of(pos))) {
                full++;
            }
        }
        int finalFull = full;
        label(
                source,
                "chests",
                finalFull + "/" + total + " full",
                finalFull == 0 ? ChatFormatting.GREEN : ChatFormatting.GRAY
        );
    }

    private static void reportMember(
            CommandSourceStack source,
            ServerLevel world,
            WreckIdentity identity,
            WreckRecord record,
            CrewMember member
    ) {
        String role = member.index == 0 ? "captain" : member.index == 1 ? "helmsman" : "sailor";
        String name = member.index == 0 ? "Captain " + identity.captainSurname() : identity.crewName(member.index);
        Entity entity = member.entityUuid != null ? world.getEntity(member.entityUuid) : null;
        String status;
        ChatFormatting colour;

        if (entity != null) {
            status = "alive";
            colour = ChatFormatting.GREEN;
        } else if (record.pacified) {
            status = "gone";
            colour = ChatFormatting.GRAY;
        } else {
            long remainingTicks = GhostCrewsConfig.get().respawnCooldownTicks - (world.getGameTime() - member.lastDeathTick);
            status = remainingTicks <= 0 ? "respawning soon" : "respawn in " + (remainingTicks / 20) + "s";
            colour = ChatFormatting.YELLOW;
        }

        label(source, role + " " + name, status, colour);
    }
}
