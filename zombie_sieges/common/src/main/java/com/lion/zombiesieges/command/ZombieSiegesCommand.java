package com.lion.zombiesieges.command;

import net.minecraft.command.permission.Permission;
import net.minecraft.command.permission.PermissionLevel;
import com.lion.zombiesieges.siege.SiegeManager;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;

public final class ZombieSiegesCommand {
    private ZombieSiegesCommand() {}

    public static void register(CommandDispatcher<ServerCommandSource> dispatcher) {
        dispatcher.register(CommandManager.literal("zombiesieges")
                .requires(source -> source.getPermissions().hasPermission(new Permission.Level(PermissionLevel.GAMEMASTERS)))
                .then(CommandManager.literal("start").executes(ZombieSiegesCommand::start))
                .then(CommandManager.literal("stop").executes(ZombieSiegesCommand::stop)));
    }

    private static int start(CommandContext<ServerCommandSource> context) throws CommandSyntaxException {
        ServerCommandSource source = context.getSource();
        ServerPlayerEntity player = source.getPlayerOrThrow();
        ServerWorld overworld = source.getServer().getOverworld();

        if (player.getEntityWorld() != overworld) {
            source.sendError(Text.literal("Zombie sieges only happen in the Overworld."));
            return 0;
        }

        if (overworld.isDay()) {
            source.sendError(Text.literal("Zombie sieges only happen at night."));
            return 0;
        }

        BlockPos anchor = player.getBlockPos();
        BlockPos origin = SiegeManager.findOrigin(overworld, anchor);

        if (origin == null) {
            source.sendError(Text.literal("No spawn point found near this village."));
            return 0;
        }

        BlockPos center = SiegeManager.findCenter(overworld, anchor);
        SiegeManager.get(overworld).startSiege(overworld, center, origin);
        source.sendFeedback(() -> Text.literal("Zombie siege started."), true);
        return 1;
    }

    private static int stop(CommandContext<ServerCommandSource> context) {
        ServerCommandSource source = context.getSource();
        ServerWorld overworld = source.getServer().getOverworld();
        int stopped = SiegeManager.get(overworld).stopAll(overworld);
        source.sendFeedback(() -> Text.literal("Stopped " + stopped + " zombie siege(s)."), true);
        return stopped;
    }
}
