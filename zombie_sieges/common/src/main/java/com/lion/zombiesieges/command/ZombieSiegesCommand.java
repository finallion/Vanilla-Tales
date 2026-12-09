package com.lion.zombiesieges.command;

import com.lion.zombiesieges.siege.SiegeManager;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permission;
import net.minecraft.server.permissions.PermissionLevel;

public final class ZombieSiegesCommand {
    private ZombieSiegesCommand() {}

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("zombiesieges")
                .requires(source -> source.permissions().hasPermission(new Permission.HasCommandLevel(PermissionLevel.GAMEMASTERS)))
                .then(Commands.literal("start").executes(ZombieSiegesCommand::start))
                .then(Commands.literal("stop").executes(ZombieSiegesCommand::stop)));
    }

    private static int start(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        CommandSourceStack source = context.getSource();
        ServerPlayer player = source.getPlayerOrException();
        ServerLevel overworld = source.getServer().overworld();

        if (player.level() != overworld) {
            source.sendFailure(Component.literal("Zombie sieges only happen in the Overworld."));
            return 0;
        }

        if (overworld.isBrightOutside()) {
            source.sendFailure(Component.literal("Zombie sieges only happen at night."));
            return 0;
        }

        BlockPos anchor = player.blockPosition();
        BlockPos origin = SiegeManager.findOrigin(overworld, anchor);

        if (origin == null) {
            source.sendFailure(Component.literal("No spawn point found near this village."));
            return 0;
        }

        BlockPos center = SiegeManager.findCenter(overworld, anchor);
        SiegeManager.get(overworld).startSiege(overworld, center, origin);
        source.sendSuccess(() -> Component.literal("Zombie siege started."), true);
        return 1;
    }

    private static int stop(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        ServerLevel overworld = source.getServer().overworld();
        int stopped = SiegeManager.get(overworld).stopAll(overworld);
        source.sendSuccess(() -> Component.literal("Stopped " + stopped + " zombie siege(s)."), true);
        return stopped;
    }
}
