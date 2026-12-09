package com.lion.illagerscouts.fabric;

import com.lion.illagerscouts.IllagerScouts;
import com.lion.illagerscouts.command.IllagerScoutsCommand;
import com.lion.illagerscouts.village.ForecastService;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;

public class IllagerScoutsFabric implements ModInitializer {
    @Override
    public void onInitialize() {
        IllagerScouts.init();
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
                IllagerScoutsCommand.register(dispatcher));
        ServerTickEvents.END_LEVEL_TICK.register(ForecastService::onEndWorldTick);
        ServerLivingEntityEvents.AFTER_DEATH.register(ForecastService::onLivingDeath);
    }
}
