package com.lion.zombiesieges.fabric;

import com.lion.zombiesieges.ZombieSieges;
import com.lion.zombiesieges.command.ZombieSiegesCommand;
import com.lion.zombiesieges.siege.SiegeManager;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;

public class ZombieSiegesFabric implements ModInitializer {
    @Override
    public void onInitialize() {
        ZombieSieges.init();
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
                ZombieSiegesCommand.register(dispatcher));
        ServerTickEvents.END_LEVEL_TICK.register(SiegeManager::onWorldTick);
    }
}