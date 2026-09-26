package com.lion.ghostcrews.fabric;

import com.lion.ghostcrews.GhostCrews;
import com.lion.ghostcrews.command.GhostCrewsCommand;
import com.lion.ghostcrews.wreck.WreckManager;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;

public class GhostCrewsFabric implements ModInitializer {
    @Override
    public void onInitialize() {
        GhostCrews.init();
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
                GhostCrewsCommand.register(dispatcher));
        ServerTickEvents.END_WORLD_TICK.register(WreckManager::tick);
        ServerLivingEntityEvents.AFTER_DEATH.register(WreckManager::onCrewDeath);
    }
}
