package com.lion.villagerpockets.forge;

import com.lion.villagerpockets.PocketsInteraction;
import com.lion.villagerpockets.VillagerPockets;
import net.minecraft.util.ActionResult;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.fml.common.Mod;

@Mod(VillagerPockets.MOD_ID)
public class VillagerPocketsForge {
    public VillagerPocketsForge() {
        VillagerPockets.init();
        MinecraftForge.EVENT_BUS.addListener(this::onEntityInteract);
    }

    private void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        ActionResult result = PocketsInteraction.onUse(
                event.getEntity(),
                event.getLevel(),
                event.getHand(),
                event.getTarget()
        );

        if (result == ActionResult.SUCCESS) {
            event.setCanceled(true);
            event.setCancellationResult(ActionResult.SUCCESS);
        }
    }
}
