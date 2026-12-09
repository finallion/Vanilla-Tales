package com.lion.illagerscouts.command;

import com.lion.illagerscouts.state.ScoutForecastState;
import com.lion.illagerscouts.village.ForecastService;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permission;
import net.minecraft.server.permissions.PermissionLevel;

public final class IllagerScoutsCommand {
    private IllagerScoutsCommand() {}

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("illagerscouts")
                .requires(source -> source.permissions().hasPermission(new Permission.HasCommandLevel(PermissionLevel.GAMEMASTERS)))
                .then(Commands.literal("forecast").executes(IllagerScoutsCommand::forecast))
                .then(Commands.literal("patrol").executes(IllagerScoutsCommand::patrol)));
    }

    private static int forecast(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        CommandSourceStack source = context.getSource();
        ServerPlayer player = source.getPlayerOrException();
        ServerLevel world = source.getLevel();
        ForecastService.Result result = ForecastService.createForecast(world, player.blockPosition(), world.getRandom());
        Component message = switch (result) {
            case CREATED -> Component.literal("Forecast created.");
            case ALREADY_FORECAST -> Component.literal("This village already has a forecast.");
            case NO_LOOKOUT -> Component.literal("No lookout spot found near that village.");
            case SPAWN_FAILED -> Component.literal("Could not spawn the scout.");
            case NO_VILLAGE -> Component.literal("No village found nearby.");
        };
        source.sendSuccess(() -> message, false);
        return result == ForecastService.Result.CREATED ? 1 : 0;
    }

    private static int patrol(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        CommandSourceStack source = context.getSource();
        ServerPlayer player = source.getPlayerOrException();
        ServerLevel world = source.getLevel();
        Long bellKey = ForecastService.nearestForecastBell(world, player.blockPosition());

        if (bellKey == null) {
            source.sendSuccess(() -> Component.literal("No forecast pending."), false);
            return 0;
        }

        ScoutForecastState state = ScoutForecastState.get(world);
        ScoutForecastState.Forecast forecast = state.get(bellKey);

        if (forecast == null || !ForecastService.triggerPatrol(world, bellKey, forecast, state)) {
            source.sendSuccess(() -> Component.literal("No valid spawn spot for the patrol."), false);
            return 0;
        }

        source.sendSuccess(() -> Component.literal("Patrol triggered."), false);
        return 1;
    }
}
