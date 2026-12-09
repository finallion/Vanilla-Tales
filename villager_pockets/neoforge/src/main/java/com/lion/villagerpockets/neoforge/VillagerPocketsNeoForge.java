package com.lion.villagerpockets.neoforge;

import com.lion.villagerpockets.PocketsInteraction;
import com.lion.villagerpockets.VillagerPockets;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.minecraft.world.InteractionResult;
import net.neoforged.fml.common.Mod;

@Mod(VillagerPockets.MOD_ID)
public class VillagerPocketsNeoForge {
    public VillagerPocketsNeoForge() {
        VillagerPockets.init();
        NeoForge.EVENT_BUS.addListener(this::onEntityInteract);
    }

    private void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        InteractionResult result = PocketsInteraction.onUse(
                event.getEntity(),
                event.getLevel(),
                event.getHand(),
                event.getTarget()
        );

        if (result == InteractionResult.SUCCESS) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
        }
    }
}
