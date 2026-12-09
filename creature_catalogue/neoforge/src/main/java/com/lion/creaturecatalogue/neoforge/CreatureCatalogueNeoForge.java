package com.lion.creaturecatalogue.neoforge;

import com.lion.creaturecatalogue.CreatureCatalogue;
import com.lion.creaturecatalogue.catalogue.CatalogueRecorder;
import com.lion.creaturecatalogue.command.CatalogueCommand;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

@Mod(CreatureCatalogue.MOD_ID)
public class CreatureCatalogueNeoForge {
    public CreatureCatalogueNeoForge() {
        CreatureCatalogue.init();
        NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent event) ->
                CatalogueCommand.register(event.getDispatcher()));
        NeoForge.EVENT_BUS.addListener((PlayerInteractEvent.EntityInteract event) ->
                CatalogueRecorder.onUseEntity(event.getEntity(), event.getLevel(), event.getHand(), event.getTarget()));
    }
}
