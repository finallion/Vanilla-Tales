package com.lion.sherdstories.forge;

import com.lion.sherdstories.SherdStories;
import com.lion.sherdstories.story.DecoratedPotInteraction;
import net.minecraft.util.ActionResult;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.fml.common.Mod;

@Mod(SherdStories.MOD_ID)
public class SherdStoriesForge {
    public SherdStoriesForge() {
        SherdStories.init();
        MinecraftForge.EVENT_BUS.addListener(this::onRightClickBlock);
    }

    private void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (event.getUseBlock() == Event.Result.DENY) {
            return;
        }

        ActionResult result = DecoratedPotInteraction.onUse(
                event.getEntity(),
                event.getLevel(),
                event.getHand(),
                event.getHitVec()
        );

        if (result == ActionResult.SUCCESS) {
            event.setCanceled(true);
            event.setCancellationResult(ActionResult.SUCCESS);
        }
    }
}