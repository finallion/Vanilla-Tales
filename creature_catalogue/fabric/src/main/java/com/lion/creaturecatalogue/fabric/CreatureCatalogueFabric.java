package com.lion.creaturecatalogue.fabric;

import com.lion.creaturecatalogue.CreatureCatalogue;
import com.lion.creaturecatalogue.catalogue.CatalogueRecorder;
import com.lion.creaturecatalogue.command.CatalogueCommand;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.world.InteractionResult;

public class CreatureCatalogueFabric implements ModInitializer {
    @Override
    public void onInitialize() {
        CreatureCatalogue.init();
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
                CatalogueCommand.register(dispatcher));
        UseEntityCallback.EVENT.register((player, world, hand, entity, hitResult) -> {
            CatalogueRecorder.onUseEntity(player, world, hand, entity);
            return InteractionResult.PASS;
        });
    }
}
