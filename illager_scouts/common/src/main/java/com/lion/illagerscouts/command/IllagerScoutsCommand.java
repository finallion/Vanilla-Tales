package com.lion.illagerscouts.command;

import net.minecraft.command.permission.Permission;
import net.minecraft.command.permission.PermissionLevel;
import com.lion.illagerscouts.state.ScoutForecastState;
import com.lion.illagerscouts.village.ForecastService;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;

public final class IllagerScoutsCommand {
    private IllagerScoutsCommand() {}

    public static void register(CommandDispatcher<ServerCommandSource> dispatcher) {
        dispatcher.register(CommandManager.literal("illagerscouts")
                .requires(source -> source.getPermissions().hasPermission(new Permission.Level(PermissionLevel.GAMEMASTERS)))
                .then(CommandManager.literal("forecast").executes(IllagerScoutsCommand::forecast))
                .then(CommandManager.literal("patrol").executes(IllagerScoutsCommand::patrol)));
    }

    private static int forecast(CommandContext<ServerCommandSource> context) throws CommandSyntaxException {
        ServerCommandSource source = context.getSource();
        ServerPlayerEntity player = source.getPlayerOrThrow();
        ServerWorld world = source.getWorld();
        ForecastService.Result result = ForecastService.createForecast(world, player.getBlockPos(), world.random);
        Text message = switch (result) {
            case CREATED -> Text.literal("Forecast created.");
            case ALREADY_FORECAST -> Text.literal("This village already has a forecast.");
            case NO_LOOKOUT -> Text.literal("No lookout spot found near that village.");
            case SPAWN_FAILED -> Text.literal("Could not spawn the scout.");
            case NO_VILLAGE -> Text.literal("No village found nearby.");
        };
        source.sendFeedback(() -> message, false);
        return result == ForecastService.Result.CREATED ? 1 : 0;
    }

    private static int patrol(CommandContext<ServerCommandSource> context) throws CommandSyntaxException {
        ServerCommandSource source = context.getSource();
        ServerPlayerEntity player = source.getPlayerOrThrow();
        ServerWorld world = source.getWorld();
        Long bellKey = ForecastService.nearestForecastBell(world, player.getBlockPos());

        if (bellKey == null) {
            source.sendFeedback(() -> Text.literal("No forecast pending."), false);
            return 0;
        }

        ScoutForecastState state = ScoutForecastState.get(world);
        ScoutForecastState.Forecast forecast = state.get(bellKey);

        if (forecast == null || !ForecastService.triggerPatrol(world, bellKey, forecast, state)) {
            source.sendFeedback(() -> Text.literal("No valid spawn spot for the patrol."), false);
            return 0;
        }

        source.sendFeedback(() -> Text.literal("Patrol triggered."), false);
        return 1;
    }
}
