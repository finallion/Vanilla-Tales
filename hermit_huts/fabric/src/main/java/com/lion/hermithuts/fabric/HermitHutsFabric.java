package com.lion.hermithuts.fabric;

import com.lion.hermithuts.HermitHuts;
import com.lion.hermithuts.command.HermitHutsCommand;
import com.lion.hermithuts.structure.HermitHutStructures;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.npc.villager.Villager;
import com.lion.hermithuts.structure.HermitTrades;

public class HermitHutsFabric implements ModInitializer {
    @Override
    public void onInitialize() {
        HermitHuts.init();
        Registry.register(BuiltInRegistries.STRUCTURE_TYPE, HermitHutStructures.STRUCTURE_ID, HermitHutStructures.STRUCTURE_TYPE);
        Registry.register(BuiltInRegistries.STRUCTURE_PIECE, HermitHutStructures.PIECE_ID, HermitHutStructures.PIECE_TYPE);
        ServerEntityEvents.ENTITY_LOAD.register((entity, world) -> {
            if (entity instanceof Villager villager) {
                HermitTrades.prepareIfPending(villager);
            }
        });
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
                HermitHutsCommand.register(dispatcher));
    }
}
