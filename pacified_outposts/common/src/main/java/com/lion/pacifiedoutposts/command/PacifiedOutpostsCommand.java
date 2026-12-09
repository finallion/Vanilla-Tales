package com.lion.pacifiedoutposts.command;

import net.minecraft.command.permission.Permission;
import net.minecraft.command.permission.PermissionLevel;
import com.lion.pacifiedoutposts.outpost.Outpost;
import com.lion.pacifiedoutposts.outpost.OutpostFinder;
import com.lion.pacifiedoutposts.outpost.OutpostManager;
import com.lion.pacifiedoutposts.outpost.TowerBanners;
import com.lion.pacifiedoutposts.state.OutpostRecord;
import com.lion.pacifiedoutposts.state.OutpostState;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;

public final class PacifiedOutpostsCommand {
    private static final int SEARCH_RANGE = 96;

    private PacifiedOutpostsCommand() {}

    public static void register(CommandDispatcher<ServerCommandSource> dispatcher) {
        dispatcher.register(CommandManager.literal("pacifiedoutposts")
                .requires(source -> source.getPermissions().hasPermission(new Permission.Level(PermissionLevel.GAMEMASTERS)))
                .then(CommandManager.literal("info").executes(PacifiedOutpostsCommand::info))
                .then(CommandManager.literal("pacify").executes(PacifiedOutpostsCommand::pacify))
                .then(CommandManager.literal("reset").executes(PacifiedOutpostsCommand::reset)));
    }

    private static int info(CommandContext<ServerCommandSource> context) {
        ServerCommandSource source = context.getSource();
        ServerWorld world = source.getWorld();
        Outpost outpost = nearest(source);

        if (outpost == null) {
            return 0;
        }

        OutpostRecord record = OutpostState.get(world).peek(outpost.key());
        boolean pacified = record != null && record.pacified;
        boolean contested = record != null && record.contested;
        String claimedBy = "nobody";

        if (record != null && record.claimedBy != null) {
            ServerPlayerEntity player = source.getServer().getPlayerManager().getPlayer(record.claimedBy);
            claimedBy = player != null ? player.getNameForScoreboard() : record.claimedBy.toString();
        }

        TowerBanners.Status status = TowerBanners.inspect(world, outpost);
        String text = "Outpost " + outpost.key() + ": pacified=" + pacified + ", claimed by " + claimedBy
                + ", contested=" + contested
                + ", raiders=" + OutpostManager.raidersIn(world, outpost.box())
                + ", defenders=" + OutpostManager.defendersOf(world, outpost)
                + ", illager banners=" + TowerBanners.illagerBannersHanging(world, outpost)
                + ", player banner on top floor=" + (status.playerBanner() != null ? "yes" : "no");
        source.sendFeedback(() -> Text.literal(text), false);
        return 1;
    }

    private static int pacify(CommandContext<ServerCommandSource> context) {
        ServerCommandSource source = context.getSource();
        ServerWorld world = source.getWorld();
        Outpost outpost = nearest(source);

        if (outpost == null) {
            return 0;
        }

        OutpostState state = OutpostState.get(world);
        OutpostManager.pacify(world, state, outpost, state.record(outpost.key()), source.getPlayer());
        source.sendFeedback(() -> Text.literal("Pacified outpost " + outpost.key()), true);
        return 1;
    }

    private static int reset(CommandContext<ServerCommandSource> context) {
        ServerCommandSource source = context.getSource();
        Outpost outpost = nearest(source);

        if (outpost == null) {
            return 0;
        }

        OutpostState.get(source.getWorld()).remove(outpost.key());
        source.sendFeedback(() -> Text.literal("Reset outpost " + outpost.key()), true);
        return 1;
    }

    private static Outpost nearest(ServerCommandSource source) {
        Outpost outpost = OutpostFinder.nearest(
                source.getWorld(),
                BlockPos.ofFloored(source.getPosition()),
                SEARCH_RANGE
        );

        if (outpost == null) {
            source.sendError(Text.literal("No outpost within " + SEARCH_RANGE + " blocks"));
        }

        return outpost;
    }
}
