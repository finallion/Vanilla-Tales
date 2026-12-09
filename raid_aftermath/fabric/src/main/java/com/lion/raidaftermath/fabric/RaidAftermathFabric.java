package com.lion.raidaftermath.fabric;

import com.lion.raidaftermath.RaidAftermath;
import com.lion.raidaftermath.command.RaidAftermathCommand;
import com.lion.raidaftermath.tick.RaidAftermathTicker;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;

public class RaidAftermathFabric implements ModInitializer {
    @Override
    public void onInitialize() {
        RaidAftermath.init();
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
                RaidAftermathCommand.register(dispatcher));
        ServerTickEvents.END_LEVEL_TICK.register(RaidAftermathTicker::onWorldTick);
    }
}
