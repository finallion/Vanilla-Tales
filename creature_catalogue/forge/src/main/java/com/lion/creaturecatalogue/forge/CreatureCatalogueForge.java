package com.lion.creaturecatalogue.forge;

import com.lion.creaturecatalogue.CreatureCatalogue;
import com.lion.creaturecatalogue.catalogue.CatalogueRecorder;
import com.lion.creaturecatalogue.command.CatalogueCommand;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.fml.common.Mod;

@Mod(CreatureCatalogue.MOD_ID)
public class CreatureCatalogueForge {
    public CreatureCatalogueForge() {
        CreatureCatalogue.init();
        MinecraftForge.EVENT_BUS.addListener((RegisterCommandsEvent event) ->
                CatalogueCommand.register(event.getDispatcher()));
        MinecraftForge.EVENT_BUS.addListener((PlayerInteractEvent.EntityInteract event) ->
                CatalogueRecorder.onUseEntity(event.getEntity(), event.getLevel(), event.getHand(), event.getTarget()));
    }
}
