package com.lion.bondedpairs.fabric;

import com.lion.bondedpairs.BondDeath;
import com.lion.bondedpairs.BondedPairs;
import com.lion.bondedpairs.BondedPairsCommand;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;

public class BondedPairsFabric implements ModInitializer {
    @Override
    public void onInitialize() {
        BondedPairs.init();
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
                BondedPairsCommand.register(dispatcher));
        ServerLivingEntityEvents.AFTER_DEATH.register(BondDeath::onDeath);
    }
}
