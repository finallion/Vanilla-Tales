package com.lion.villagerpockets.fabric;

import com.lion.villagerpockets.PocketsInteraction;
import com.lion.villagerpockets.VillagerPockets;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.util.ActionResult;

public class VillagerPocketsFabric implements ModInitializer {
    @Override
    public void onInitialize() {
        VillagerPockets.init();
        UseEntityCallback.EVENT.register((player, world, hand, entity, hit) ->
            hit != null ? ActionResult.PASS : PocketsInteraction.onUse(player, world, hand, entity));
    }
}
