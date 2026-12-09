package com.lion.pacifiedoutposts.command;

import com.lion.pacifiedoutposts.outpost.Outpost;
import com.lion.pacifiedoutposts.outpost.OutpostFinder;
import com.lion.pacifiedoutposts.outpost.OutpostManager;
import com.lion.pacifiedoutposts.outpost.TowerBanners;
import com.lion.pacifiedoutposts.state.OutpostRecord;
import com.lion.pacifiedoutposts.state.OutpostState;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permission;
import net.minecraft.server.permissions.PermissionLevel;

public final class PacifiedOutpostsCommand {
    private static final int SEARCH_RANGE = 96;

    private PacifiedOutpostsCommand() {}

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("pacifiedoutposts")
                .requires(source -> source.permissions().hasPermission(new Permission.HasCommandLevel(PermissionLevel.GAMEMASTERS)))
                .then(Commands.literal("info").executes(PacifiedOutpostsCommand::info))
                .then(Commands.literal("pacify").executes(PacifiedOutpostsCommand::pacify))
                .then(Commands.literal("reset").executes(PacifiedOutpostsCommand::reset)));
    }

    private static int info(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        ServerLevel world = source.getLevel();
        Outpost outpost = nearest(source);

        if (outpost == null) {
            return 0;
        }

        OutpostRecord record = OutpostState.get(world).peek(outpost.key());
        boolean pacified = record != null && record.pacified;
        boolean contested = record != null && record.contested;
        String claimedBy = "nobody";

        if (record != null && record.claimedBy != null) {
            ServerPlayer player = source.getServer().getPlayerList().getPlayer(record.claimedBy);
            claimedBy = player != null ? player.getScoreboardName() : record.claimedBy.toString();
        }

        TowerBanners.Status status = TowerBanners.inspect(world, outpost);
        String text = "Outpost " + outpost.key() + ": pacified=" + pacified + ", claimed by " + claimedBy
                + ", contested=" + contested
                + ", raiders=" + OutpostManager.raidersIn(world, outpost.box())
                + ", defenders=" + OutpostManager.defendersOf(world, outpost)
                + ", illager banners=" + TowerBanners.illagerBannersHanging(world, outpost)
                + ", player banner on top floor=" + (status.playerBanner() != null ? "yes" : "no");
        source.sendSuccess(() -> Component.literal(text), false);
        return 1;
    }

    private static int pacify(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        ServerLevel world = source.getLevel();
        Outpost outpost = nearest(source);

        if (outpost == null) {
            return 0;
        }

        OutpostState state = OutpostState.get(world);
        OutpostManager.pacify(world, state, outpost, state.record(outpost.key()), source.getPlayer());
        source.sendSuccess(() -> Component.literal("Pacified outpost " + outpost.key()), true);
        return 1;
    }

    private static int reset(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        Outpost outpost = nearest(source);

        if (outpost == null) {
            return 0;
        }

        OutpostState.get(source.getLevel()).remove(outpost.key());
        source.sendSuccess(() -> Component.literal("Reset outpost " + outpost.key()), true);
        return 1;
    }

    private static Outpost nearest(CommandSourceStack source) {
        Outpost outpost = OutpostFinder.nearest(
                source.getLevel(),
                BlockPos.containing(source.getPosition()),
                SEARCH_RANGE
        );

        if (outpost == null) {
            source.sendFailure(Component.literal("No outpost within " + SEARCH_RANGE + " blocks"));
        }

        return outpost;
    }
}
