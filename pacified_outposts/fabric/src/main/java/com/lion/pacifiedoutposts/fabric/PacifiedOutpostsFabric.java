package com.lion.pacifiedoutposts.fabric;

import com.lion.pacifiedoutposts.PacifiedOutposts;
import com.lion.pacifiedoutposts.command.PacifiedOutpostsCommand;
import com.lion.pacifiedoutposts.outpost.OutpostManager;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;

public class PacifiedOutpostsFabric implements ModInitializer {
    @Override
    public void onInitialize() {
        PacifiedOutposts.init();
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
                PacifiedOutpostsCommand.register(dispatcher));
        ServerTickEvents.END_WORLD_TICK.register(OutpostManager::tick);
    }
}
